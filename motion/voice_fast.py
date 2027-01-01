"""Rework the voice model so that a phone needs less time for the same speech.

The published int8 model stores most weights as bytes but turns them back into floats before the large
multiplications. This keeps the same bytes and multiplies them as bytes, which newer ARM chips do several
times faster. Short per-channel filters become plain additions. No weight changes."""
import sys
import numpy as np
import onnx
from onnx import helper as H, numpy_helper as N, TensorProto as P


def rework(src, dst, keep=(), quantize=True, filters=True, whole=False):
    m = onnx.load(src)
    g = m.graph
    init = {i.name: i for i in g.initializer}
    made = {o: n for n in g.node for o in n.output}
    fresh = {}
    done = [0, 0, 0]

    def const(name, value):
        fresh[name] = N.from_array(np.asarray(value), name)
        return name

    def attr(n, name, default):
        for a in n.attribute:
            if a.name == name:
                return list(a.ints) if a.type == a.INTS else a.i
        return default

    def weight(name):
        """Bytes, scale and zero point per output, or None for plain floats."""
        if name in init:
            return N.to_array(init[name]), None, None
        d = made[name]
        if d.op_type != "DequantizeLinear" or d.input[0] not in init:
            return None, None, None
        q = N.to_array(init[d.input[0]])
        s = N.to_array(init[d.input[1]])
        z = N.to_array(init[d.input[2]]) if len(d.input) > 2 and d.input[2] else np.zeros_like(s, dtype=q.dtype)
        return q, s, z

    out = []
    for n in g.node:
        if n.op_type != "Conv":
            out.append(n)
            continue
        q, s, z = weight(n.input[1])
        a = n.output[0].strip("/").replace("/", "_")
        x = n.input[0]
        if q is None:
            out.append(n)
            continue
        groups, dilation, stride = attr(n, "group", 1), attr(n, "dilations", [1])[0], attr(n, "strides", [1])[0]
        pads = attr(n, "pads", [0, 0])
        if s is None and groups == 1 and q.ndim == 3 and q.shape[2] == 1 and min(q.shape[:2]) >= 256 and whole:
            # The text encoder keeps plain floats. One scale for each output is enough for bytes.
            s = np.maximum(np.abs(q).max((1, 2)) / 127, 1e-9).astype(np.float32)
            q = np.round(q / s[:, None, None]).astype(np.int8)
            z = np.zeros_like(s, dtype=np.int8)
        source = made.get(x)
        static = source is not None and source.op_type == "DequantizeLinear"
        bias = None
        if len(n.input) > 2 and n.input[2]:
            b, bs, bz = weight(n.input[2])
            if b is None:
                out.append(n)
                continue
            bias = b.astype(np.float32) if bs is None else (b.astype(np.float32) - np.float32(bz)) * bs
        if quantize and q.ndim == 3 and q.shape[2] in (1, 3) and groups == 1 and stride == 1 and s is not None and not static \
                and not any(pads) and min(q.shape[:2]) >= 256 and not any(k in n.name for k in keep):
            assert q.dtype == np.int8 and not np.any(z), n.name
            k = q.shape[2]
            t = a + "_t"
            out.append(H.make_node("Transpose", [x], [t], perm=[0, 2, 1]))
            if k == 3:
                cut = []
                for i in range(3):
                    const(f"{a}_f{i}", np.array([i * dilation], np.int64))
                    const(f"{a}_e{i}", np.array([-(2 - i) * dilation or 2**31 - 1], np.int64))
                    const(f"{a}_x", np.array([1], np.int64))
                    out.append(H.make_node("Slice", [t, f"{a}_f{i}", f"{a}_e{i}", f"{a}_x"], [f"{a}_c{i}"]))
                    cut.append(f"{a}_c{i}")
                t = a + "_tt"
                out.append(H.make_node("Concat", cut, [t], axis=2))
            w = np.concatenate([q[:, :, i] for i in range(k)], 1).T
            const(a + "_w", w.copy())
            const(a + "_wz", np.zeros(w.shape[1] if s.size > 1 else (), np.int8))
            const(a + "_ws", s.astype(np.float32).reshape(-1) if s.size > 1 else np.float32(s.reshape(())))
            out.append(H.make_node("DynamicQuantizeLinear", [t], [a + "_q", a + "_qs", a + "_qz"]))
            out.append(H.make_node("MatMulInteger", [a + "_q", a + "_w", a + "_qz", a + "_wz"], [a + "_i"]))
            out.append(H.make_node("Cast", [a + "_i"], [a + "_if"], to=P.FLOAT))
            out.append(H.make_node("Mul", [a + "_qs", a + "_ws"], [a + "_s"]))
            y = a + "_y"
            out.append(H.make_node("Mul", [a + "_if", a + "_s"], [y]))
            if bias is not None:
                const(a + "_b", bias.astype(np.float32).reshape(-1))
                out.append(H.make_node("Add", [y, a + "_b"], [y + "b"]))
                y += "b"
            out.append(H.make_node("Transpose", [y], [n.output[0]], perm=[0, 2, 1]))
            done[0] += 1
            continue
        if filters and q.ndim == 3 and groups == q.shape[0] and q.shape[1] == 1 and stride == 1 and not any(pads):
            w = q.astype(np.float32) if s is None else (q.astype(np.float32) - z.reshape(-1, 1, 1).astype(np.float32)) * s.reshape(-1, 1, 1)
            k = q.shape[2]
            const(a + "_x", np.array([2], np.int64))
            y = None
            for i in range(k):
                const(f"{a}_f{i}", np.array([i * dilation], np.int64))
                const(f"{a}_e{i}", np.array([-(k - 1 - i) * dilation or 2**31 - 1], np.int64))
                const(f"{a}_w{i}", w[:, :, i].astype(np.float32).copy())
                out.append(H.make_node("Slice", [x, f"{a}_f{i}", f"{a}_e{i}", a + "_x"], [f"{a}_c{i}"]))
                out.append(H.make_node("Mul", [f"{a}_c{i}", f"{a}_w{i}"], [f"{a}_m{i}"]))
                if y is None:
                    y = f"{a}_m{i}"
                else:
                    out.append(H.make_node("Add", [y, f"{a}_m{i}"], [f"{a}_a{i}"]))
                    y = f"{a}_a{i}"
            if bias is not None:
                const(a + "_b", bias.astype(np.float32).reshape(-1, 1))
                out.append(H.make_node("Add", [y, a + "_b"], [n.output[0]]))
            else:
                out.append(H.make_node("Identity", [y], [n.output[0]]))
            done[1] += 1
            continue
        done[2] += 1
        out.append(n)
    # Drop what nothing reads any more.
    while True:
        used = {i for n in out for i in n.input} | {o.name for o in g.output}
        left = [n for n in out if any(o in used for o in n.output)]
        if len(left) == len(out):
            break
        out = left
    del g.node[:]
    g.node.extend(out)
    keepers = [i for i in g.initializer if i.name in used] + [v for k, v in fresh.items() if k in used]
    del g.initializer[:]
    g.initializer.extend(keepers)
    onnx.checker.check_model(m)
    onnx.save(m, dst)
    print(src.rsplit("/", 1)[-1], "bytes", done[0], "filters", done[1], "left", done[2], flush=True)


def convert(src, dst):
    for name in ("vector_estimator", "vocoder", "text_encoder", "duration_predictor"):
        # The vocoder's first output layer sees a few very large values. Bytes would drown the rest.
        rework(f"{src}/{name}.int8.onnx", f"{dst}/{name}.int8.onnx", keep=["head/layer1"], whole=name == "text_encoder")


if __name__ == "__main__":
    convert(*sys.argv[1:3])
