"""Turn the quantized activations and weights of a model back into plain float math."""
import onnx,sys,numpy as np
from onnx import numpy_helper as h,helper
def convert(src,dst):
    m=onnx.load(src);g=m.graph;init={i.name:i for i in g.initializer}
    val=lambda n:h.to_array(init[n])
    prod={o:n for n in g.node for o in n.output}
    new={};drop=[];alias={}
    for n in g.node:
        if n.op_type=='DequantizeLinear' and n.input[0] in init:
            q=val(n.input[0]).astype(np.int32);s=val(n.input[1]).astype(np.float32);z=val(n.input[2]).astype(np.int32) if len(n.input)>2 and n.input[2] else np.zeros_like(s,dtype=np.int32)
            ax=next((a.i for a in n.attribute if a.name=='axis'),1)
            if s.ndim==1 and s.size>1:
                sh=[1]*q.ndim;sh[ax]=-1;s=s.reshape(sh);z=z.reshape(sh)
            elif s.size==1:s=s.reshape(());z=z.reshape(())
            w=((q-z)*s).astype(np.float32);new[n.output[0]]=w;drop.append(id(n))
    for n in g.node:
        if n.op_type=='DequantizeLinear' and n.input[0] not in init:
            q=prod.get(n.input[0])
            if q is not None and q.op_type=='QuantizeLinear':alias[n.output[0]]=q.input[0];drop+= [id(n),id(q)]
    left=[n for n in g.node if id(n) not in drop]
    # MatMulInteger/ConvInteger from dynamic quantization: DQL(x)->Integer->Cast->Mul(scale)
    use={}
    for n in left:
        for i in n.input:use.setdefault(i,[]).append(n)
    out=[];gone=set();rep={}
    for n in left:
        if n.op_type in('MatMulInteger','ConvInteger') and n.input[1] in init:
            d=prod[n.input[0]];assert d.op_type=='DynamicQuantizeLinear'
            c=use[n.output[0]][0];assert c.op_type=='Cast'
            mul=use[c.output[0]][0];assert mul.op_type=='Mul'
            sc=[i for i in mul.input if i!=c.output[0]][0];sn=prod[sc];assert sn.op_type=='Mul'
            ws=[i for i in sn.input if i in init][0]
            q=val(n.input[1]).astype(np.int32);z=val(n.input[3]).astype(np.int32) if len(n.input)>3 and n.input[3] else 0
            w=((q-z)*val(ws)).astype(np.float32);nm=n.input[1]+'_f'
            new[nm]=w;k=helper.make_node('MatMul' if n.op_type=='MatMulInteger' else 'Conv',[d.input[0],nm],[mul.output[0]],name=n.name+'_f')
            if n.op_type=='ConvInteger':k.attribute.extend(n.attribute)
            rep[id(mul)]=k;gone|={id(n),id(c),id(sn),id(d)}
    for n in left:
        if id(n) in gone:continue
        n=rep.get(id(n),n)
        for i,x in enumerate(n.input):
            while x in alias:x=alias[x]
            n.input[i]=x
        out.append(n)
    del g.node[:];g.node.extend(out)
    for k,w in new.items():g.initializer.append(h.from_array(w,k))
    used={i for n in g.node for i in n.input};keep=[i for i in g.initializer if i.name in used];del g.initializer[:];g.initializer.extend(keep)
    onnx.save(m,dst);return m
if __name__=='__main__':
    import os,shutil;os.makedirs('model/float',exist_ok=True)
    for n in ('duration_predictor','text_encoder','vector_estimator','vocoder'):
        convert(f'model/int8/{n}.int8.onnx',f'model/float/{n}.onnx');print(n,os.path.getsize(f'model/float/{n}.onnx')//2**20,'MB')
