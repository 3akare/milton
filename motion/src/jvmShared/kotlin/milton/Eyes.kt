package app.readmilton.study

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.roundToInt
import milton.Glyph

/** One page as gray levels, white being 255. */
internal class Gray(val width:Int,val height:Int,val data:ByteArray){
    fun at(x:Int,y:Int)=data[y.coerceIn(0,height-1)*width+x.coerceIn(0,width-1)].toInt() and 255
    fun smooth(x:Float,y:Float):Float {
        val a=kotlin.math.floor(x).toInt();val b=kotlin.math.floor(y).toInt()
        val u=x-a;val v=y-b
        return (at(a,b)*(1-u)+at(a+1,b)*u)*(1-v)+(at(a,b+1)*(1-u)+at(a+1,b+1)*u)*v
    }
}

/** Reads the words in a picture of a page, on the phone and without a network. One model finds the lines and a
 * second reads each of them. Both are PaddleOCR, under Apache-2.0. The second knows the Latin alphabet. */
internal class Eyes(finder:ByteArray,reader:ByteArray,letters:String,threads:Int):AutoCloseable{
    private val env=OrtEnvironment.getEnvironment()
    private val options=OrtSession.SessionOptions().apply{
        setIntraOpNumThreads(threads)
        // Every line has another width, so remembered buffers would only pile up.
        setMemoryPatternOptimization(false)
        setCPUArenaAllocator(false)
    }
    private val find=env.createSession(finder,options)
    private val read=env.createSession(reader,options)
    private val letters=letters.trimEnd('\n').split('\n').map{it.trimEnd('\r')}
    /** A line of text: its middle, its slope and how tall it is, in pixels. */
    private class Strip(val left:Float,val right:Float,val middle:Float,val slope:Float,val tall:Float,val top:Float)

    /** The characters of a page with their places, as fractions of its width. [go] is asked between lines and may throw. */
    fun glyphs(page:Gray,go:()->Unit={}):List<Glyph> {
        val strips=lines(page)
        go()
        class Said(val strip:Strip,val text:String,val at:FloatArray,val sure:Float)
        val said=strips.mapNotNull{s->
            go()
            letters(page,s)?.let{(text,at,sure)->Said(s,text,at,sure)}
        }.filter{it.sure>.62f}
        if(said.isEmpty())return emptyList()
        // Lines of body text differ by a pixel or two. Taking those for headings would break the prose.
        val usual=said.flatMap{x->List(x.text.length.coerceAtMost(200)){x.strip.tall}}.sorted().let{it[it.size/2]}
        val out=ArrayList<Glyph>()
        for(x in said){
            val s=x.strip
            val tall=if(abs(s.tall-usual)<usual*.22f)usual else s.tall
            val size=tall*.8f/page.width
            val low=(s.middle+tall*.42f)/page.width
            for(i in x.text.indices){
                val from=if(i==0)s.left else (x.at[i-1]+x.at[i])/2
                val to=if(i==x.text.lastIndex)s.right else (x.at[i]+x.at[i+1])/2
                if(to>from)out.add(Glyph(x.text[i].toString(),from/page.width,low-size*.98f,to/page.width,low,size))
            }
        }
        return out
    }
    private fun lines(page:Gray):List<Strip> {
        val scale=1280f/maxOf(page.width,page.height)
        val w=((page.width*scale/32).roundToInt()*32).coerceAtLeast(32)
        val h=((page.height*scale/32).roundToInt()*32).coerceAtLeast(32)
        val fx=page.width.toFloat()/w;val fy=page.height.toFloat()/h
        val input=FloatBuffer.allocate(3*w*h)
        val mean=floatArrayOf(.485f,.456f,.406f);val spread=floatArrayOf(.229f,.224f,.225f)
        for(y in 0 until h)for(x in 0 until w){
            // The average of the pixels that this one stands for.
            val a=(x*fx).toInt();val b=((x+1)*fx).toInt().coerceAtLeast(a+1)
            val c=(y*fy).toInt();val d=((y+1)*fy).toInt().coerceAtLeast(c+1)
            var sum=0
            for(v in c until d)for(u in a until b)sum+=page.at(u,v)
            val value=sum/((b-a)*(d-c)*255f)
            for(k in 0..2)input.put(k*w*h+y*w+x,(value-mean[k])/spread[k])
        }
        val heat=OnnxTensor.createTensor(env,input,longArrayOf(1,3,h.toLong(),w.toLong())).use{x->
            find.run(mapOf(find.inputNames.first() to x)).use{(it[0] as OnnxTensor).floatBuffer.let{b->FloatArray(b.remaining()).also(b::get)}}
        }
        val seen=BooleanArray(w*h)
        val queue=IntArray(w*h)
        val out=mutableListOf<Strip>()
        for(start in heat.indices){
            if(seen[start]||heat[start]<=.3f)continue
            var head=0;var tail=0
            queue[tail++]=start;seen[start]=true
            var a=w;var b=0;var c=h;var d=0
            var sum=0.0;var sx=0.0;var sy=0.0;var sxx=0.0;var sxy=0.0
            while(head<tail){
                val i=queue[head++];val x=i%w;val y=i/w
                a=minOf(a,x);b=maxOf(b,x);c=minOf(c,y);d=maxOf(d,y)
                sum+=heat[i];sx+=x;sy+=y;sxx+=x.toDouble()*x;sxy+=x.toDouble()*y
                for(v in maxOf(0,y-1)..minOf(h-1,y+1))for(u in maxOf(0,x-1)..minOf(w-1,x+1)){
                    val k=v*w+u
                    if(!seen[k]&&heat[k]>.3f){seen[k]=true;queue[tail++]=k}
                }
            }
            val wide=b-a+1f;val high=d-c+1f
            if(tail<12||sum/tail<.5||high<3||high>wide*3&&high>40)continue
            val long=wide>high*4
            // A scan is rarely straight. Follow the line instead of cutting a level box out of it.
            val slope=if(long)((sxy-sx*sy/tail)/(sxx-sx*sx/tail)).toFloat().coerceIn(-.12f,.12f) else 0f
            val thick=if(long)minOf(high,tail/wide) else high
            // The finder marks the heart of a line. The letters reach a little further.
            val grow=wide*thick*1.6f/(2*(wide+thick))
            val middle=if(long)(sy/tail).toFloat()+.5f else (c+d+1)/2f
            // A full stop at the end is easily cut off, so look a little past it.
            val spare=(thick+2*grow)*.22f
            out.add(Strip((a-grow-spare*.5f).coerceAtLeast(0f)*fx,minOf(w.toFloat(),b+1+grow+spare)*fx,middle*fy,slope*fy/fx,(thick+2*grow)*fy,c*fy))
        }
        return out.sortedWith(compareBy({(it.top/8).toInt()},{it.left}))
    }
    private fun letters(page:Gray,s:Strip):Triple<String,FloatArray,Float>? {
        val high=48
        val wide=((s.right-s.left)/s.tall*high).roundToInt().coerceIn(16,2400)
        val step=s.tall/high;val across=(s.right-s.left)/wide
        val fine=step.coerceAtLeast(1f).let{kotlin.math.ceil(it-.2f).toInt().coerceIn(1,4)}
        val input=FloatBuffer.allocate(3*high*wide)
        val centre=(s.left+s.right)/2
        val levels=FloatArray(high*wide)
        for(x in 0 until wide)for(y in 0 until high){
            var sum=0f
            for(i in 0 until fine)for(j in 0 until fine){
                val px=s.left+(x+(i+.5f)/fine)*across
                val py=s.middle+(px-centre)*s.slope+(y+(j+.5f)/fine-high/2f)*step
                sum+=page.smooth(px-.5f,py-.5f)
            }
            val value=sum/(fine*fine)/127.5f-1
            levels[y*wide+x]=value
            for(k in 0..2)input.put((k*high+y)*wide+x,value)
        }
        OnnxTensor.createTensor(env,input,longArrayOf(1,3,high.toLong(),wide.toLong())).use{x->
            read.run(mapOf(read.inputNames.first() to x)).use{result->
                val tensor=result[0] as OnnxTensor
                val (_,steps,kinds)=tensor.info.shape.map{it.toInt()}
                val odds=tensor.floatBuffer
                val text=StringBuilder();val at=ArrayList<Float>()
                var before=0;var sure=0f
                for(t in 0 until steps){
                    var best=0
                    for(k in 1 until kinds)if(odds.get(t*kinds+k)>odds.get(t*kinds+best))best=k
                    if(best!=0&&best!=before){
                        // The last kind is the space between words.
                        val said=if(best<=letters.size)letters[best-1] else " "
                        for(c in said){text.append(c);at.add(s.left+(t+.5f)/steps*(s.right-s.left))}
                        sure+=odds.get(t*kinds+best)
                    }
                    before=best
                }
                val from=text.indexOfFirst{!it.isWhitespace()}
                if(from<0)return null
                val to=text.indexOfLast{!it.isWhitespace()}+1
                val sureness=sure/text.length
                // The reader often misses a narrow space. The white between two words shows where it is.
                val gaps=gaps(levels,wide).filter{it.first>0&&it.last<wide-1}
                val spaced=StringBuilder();val places=ArrayList<Float>()
                val between=(from until to-1).map{i->
                    val a=(at[i]-s.left)/across;val b=(at[i+1]-s.left)/across
                    // A reading can lie half a letter beside its place.
                    gaps.filter{(it.first+it.last)/2f in a-3f..b+3f}.maxOfOrNull{it.last-it.first+1}?:0
                }
                val letterGap=between.filterIndexed{i,_->text[from+i]!=' '&&text[from+i+1]!=' '}.sorted().let{if(it.isEmpty())0 else it[it.size/2]}
                // The spaces it did see show how wide one is here. The white after a T or a 1 is narrower.
                val seen=between.filterIndexed{i,_->text[from+i]==' '||text[from+i+1]==' '}.filter{it>0}.sorted()
                val space=maxOf(7,letterGap*2+3,if(seen.size<2)0 else seen[seen.size/2]*3/4)
                var used=-1
                for(i in from until to){
                    spaced.append(text[i]);places.add(at[i])
                    if(i==to-1||text[i]==' '||text[i+1]==' ')continue
                    val a=(at[i]-s.left)/across;val b=(at[i+1]-s.left)/across
                    val gap=gaps.firstOrNull{it.first>used&&it.last-it.first+1>=space&&(it.first+it.last)/2f in a..b}?:continue
                    used=gap.last
                    spaced.append(' ');places.add(s.left+(gap.first+gap.last)/2f*across)
                }
                // A capital I and a one look alike. Between letters it is an I.
                return Triple(one.replace(spaced){it.value.replace('1','I')},places.toFloatArray(),sureness)
            }
        }
    }
    private val one=Regex("(?<![\\p{L}\\p{N}.,])1(?=(?:n|f|t|s)(?![\\p{L}\\p{N}])|['’](?:m|ll|ve|d))")
    /** Runs of white columns across a line of text. */
    private fun gaps(levels:FloatArray,wide:Int):List<IntRange> {
        val sorted=levels.sortedArray()
        val paper=sorted[(sorted.size*.85f).toInt()];val ink=sorted[(sorted.size*.02f).toInt()]
        val limit=paper-(paper-ink)*.42f
        val out=mutableListOf<IntRange>()
        var from=-1
        for(x in 0..wide){
            val white=x<wide&&(7..41).none{levels[it*wide+x]<limit}
            if(white&&from<0)from=x
            if(!white&&from>=0){out.add(from until x);from=-1}
        }
        return out
    }
    override fun close(){find.close();read.close();options.close()}
}

/** Characters found on a scanned page, one line of text each, so a page is read only once. */
internal fun packGlyphs(all:List<Glyph>)=all.joinToString("\n"){g->
    g.text+"\t"+listOf(g.left,g.top,g.right,g.bottom,g.size).joinToString("\t"){(it*100000).roundToInt().toString(36)}
}
internal fun unpackGlyphs(text:String)=text.split('\n').mapNotNull{line->
    val p=line.split('\t')
    if(p.size!=6)return@mapNotNull null
    val n=p.drop(1).map{(it.toIntOrNull(36)?:return@mapNotNull null)/100000f}
    Glyph(p[0],n[0],n[1],n[2],n[3],n[4])
}
