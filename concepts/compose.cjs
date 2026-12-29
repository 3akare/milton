// Render six static design plates. All image and type assets are local.
const fs=require('fs'), React=require('react'),{renderToStaticMarkup}=require('react-dom/server'),icons=require('lucide-react')
function ic(name,size=21,w=1.8){return renderToStaticMarkup(React.createElement(icons[name],{size,strokeWidth:w,absoluteStrokeWidth:true}))}
const library=[
[4,'Moby Dick','Herman Melville',38,'EPUB','Today'],
[1,'The Great Gatsby','F. Scott Fitzgerald',64,'EPUB','Yesterday'],
[2,'Pride and Prejudice','Jane Austen',12,'EPUB','Monday'],
[3,'The Time Machine','H. G. Wells',0,'PDF','Sunday'],
[6,'Alice’s Adventures in Wonderland','Lewis Carroll',0,'EPUB','Sunday'],
[5,'Frankenstein','Mary Shelley',0,'EPUB','Saturday'],
[0,'Kokoro','Natsume Sōseki',0,'EPUB','Saturday'],
[7,'Sherlock Holmes','Arthur Conan Doyle',0,'PDF','Friday'],
[8,'The Picture of Dorian Gray','Oscar Wilde',0,'EPUB','Friday'],
[9,'Treasure Island','Robert Louis Stevenson',0,'EPUB','Thursday'],
[10,'Emma','Jane Austen',0,'EPUB','Thursday'],
[11,'Dracula','Bram Stoker',0,'EPUB','Wednesday']]
const cover=i=>'<div class="cover"><img alt="'+library[i][1]+'" src="assets/'+library[i][0]+'.webp"></div>'
const dot=ic('Ellipsis',21,2.3)
const prog=p=>'<div class="prog"><i style="width:'+p+'%"></i></div>'
function status(){return '<div class="status">9:41<span></span><div>'+ic('Wifi',16,2)+ic('Signal',16,2.3)+ic('BatteryFull',22,1.6)+'</div></div>'}
function header(v,wide){
return '<header><h1>Library</h1><div class="tools">'+(wide?'<span class="search">'+ic('Search',17)+' Search library <kbd>/</kbd></span>':'')+'<div class="group"><span>'+ic(v==='c'?'ArrowUpDown':'ListFilter',22)+'</span><span>'+ic('Plus',25,2)+'</span></div></div></header>'
}
function nav(v){return '<nav>'+['Library','Collections','Search'].map((label,i)=>'<div>'+ic(['Library','Layers','Search'][i],23,i===0?2.25:1.75)+label+'</div>').join('')+'</nav><div class="gesture"></div>'}
const row=(i,iswide)=>{const [id,title,author,p,format,last]=library[i];return '<div class="entry">'+cover(i)+'<div class="meta"><b>'+title+'</b><span>'+author+'</span>'+(iswide?'':'<small>'+(p?prog(p)+p+'%':format+' &nbsp; · &nbsp; Unread')+'</small>')+'</div>'+(iswide?'<span>'+format+'</span><span class="value">'+(p?prog(p)+p+'%':'Unread')+'</span><span>'+last+'</span>':'')+dot+'</div>'}
function shelf(v,wide){
 if(v==='c')return '<div class="rows">'+(wide?'<div class="thead"><span>Title and author</span><span>Format</span><span>Progress</span><span>Recent ↓</span><span></span></div>':'')+library.map((_,i)=>row(i,wide)).join('')+'</div>'
 return '<div class="grid">'+library.map(([id,title,author,p,format],i)=>i<(v==='a'?1:3)?'':'<div class="book">'+cover(i)+'<div class="info">'+(p?prog(p)+p+'%':format)+dot+'</div></div>').join('')+'</div>'
}
function current(v,wide){
 if(v==='c')return ''
 if(v==='a')return '<div class="continue">'+cover(0)+'<div><small>Continue reading</small><b>Moby Dick</b><div class="percent">'+prog(38)+' 38%</div></div>'+(wide?'<div class="read">'+ic('BookOpen',19)+' Resume</div>':ic('ChevronRight',20,2))+'</div>'
 return '<div class="focus"><div class="stack">'+cover(2)+cover(0)+cover(1)+'</div><div class="read glass">'+ic('BookOpen',19)+'<strong>Resume</strong><em></em>38%'+ic('ChevronRight',16)+'</div></div>'
}
function sub(v,wide){
 return '<div class="sub">'+(v==='c'?'<span class="count">12 BOOKS</span>':v==='a'?'<h2>More books</h2>':'<h2>Unread</h2>')+'<span class="sort">Recent '+ic('ChevronDown',16)+'</span>'+(wide||v==='c'?'<span class="mode">'+ic(v==='c'?'LayoutGrid':'List',19)+'</span>':'')+'</div>'
}
function side(){
 return '<aside><h2>Milton</h2>'+['Library','Reading','Favorites','Finished','Bookmarks'].map((s,i)=>'<div>'+ic(['Library','BookOpen','Heart','CircleCheck','Bookmark'][i],19)+s+(i===0?'<span>12</span>':'')+'</div>').join('')+'<small>Collections '+ic('Plus',17)+'</small>'+['Classics','Book club','Weekend reads'].map(s=>'<div>'+ic('Folder',18)+s+'</div>').join('')+'<div class="settings">'+ic('Settings',19)+'Settings</div></aside>'
}
const plate=(v,wide=false)=>'<section class="'+(wide?'desktop':'phone')+' '+v+'">'+(wide?side():status())+'<main>'+header(v,wide)+current(v,wide)+sub(v,wide)+shelf(v,wide)+'</main>'+(wide?'':nav(v))+'</section>'
const head='<meta charset="utf-8"><link rel="stylesheet" href="design.css"><title>Milton · Library studies</title>'
const names=['Books','Liquid Glass','Editorial']
const variants=['a','b','c']
for(const wide of [false,true]){
const plates=variants.map((v,i)=>'<article><label><span>'+v.toUpperCase()+'</span>'+names[i]+'</label>'+plate(v,wide)+'</article>')
fs.writeFileSync((wide?'desktop':'android')+'.html','<!doctype html><html lang="en">'+head+'<body class="'+(wide?'wide':'compact')+'"><div class="board">'+plates.join('')+'</div></body></html>')
}
