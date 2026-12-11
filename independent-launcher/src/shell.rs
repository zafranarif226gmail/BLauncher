//! Rust-owned shell state and software UI. No toolkit/launcher source is inherited.
//! Rendering is separate from Android, so layout, navigation and pointer mapping are host-testable.
use crate::{InstanceId, RelativePath};

pub const WIDTH: usize = 400;
pub const HEIGHT: usize = 760;
const BG: u32 = rgba(0,30,21);
const PANEL: u32 = rgba(6,46,34);
const INK: u32 = rgba(255,248,228);
const MUTED: u32 = rgba(157,190,171);
const GREEN: u32 = rgba(18,184,123);
const RED: u32 = rgba(255,130,130);
const LOGO: &[u8] = include_bytes!("../android/assets/doorway-b.rgb");
const fn rgba(r: u8,g: u8,b: u8) -> u32 { u32::from_le_bytes([r,g,b,255]) }

#[derive(Debug,Clone,Copy,PartialEq,Eq)]
pub enum Page { Startup, Home, Status, About }
#[derive(Debug,Clone,Copy,PartialEq,Eq)]
pub enum Startup { Checking, Ready, Failed }
#[derive(Debug,Clone)]
pub struct Shell { pub page: Page, pub startup: Startup }
impl Default for Shell {
    fn default() -> Self { Self { page:Page::Startup, startup:Startup::Checking } }
}
impl Shell {
    /// Actual in-memory checks; platform storage readiness is supplied by the Android adapter.
    /// No delay, timer, network probe, synthetic percentage, or game-ready claim.
    pub fn initialize(&mut self, storage_ready: bool) {
        let valid=InstanceId::new("default").is_ok() && RelativePath::new("instances/default").is_ok();
        self.startup=if valid && storage_ready { Startup::Ready } else { Startup::Failed };
    }
    pub fn tap(&mut self, x: usize,y: usize) {
        if self.page==Page::Startup {
            if self.startup==Startup::Ready && (32..368).contains(&x) && (494..552).contains(&y) { self.page=Page::Home; }
        } else if (626..684).contains(&y) {
            self.page=match x {32..=139=>Page::Home,146..=253=>Page::Status,260..=367=>Page::About,_=>self.page};
        }
    }
    pub fn back(&mut self) -> bool {
        if matches!(self.page,Page::Status|Page::About) { self.page=Page::Home;true } else { false }
    }
    pub fn render(&self) -> Canvas {
        let mut c=Canvas { pixels:vec![BG;WIDTH*HEIGHT] };
        c.text(32,30,"BLAUNCHER / RUST PREVIEW",1,MUTED);
        c.logo(152,68);
        c.text(92,191,"BLAUNCHER",4,INK);
        c.text(116,237,"YOUR NEXT CHAPTER",1,GREEN);
        c.rect(32,278,336,2,GREEN);
        match self.page {
            Page::Startup=>{
                c.text(32,313,"STARTING YOUR LAUNCHER",2,INK);
                c.text(32,356,"ORIGINAL RUST ANDROID SHELL",1,MUTED);
                let ready=self.startup==Startup::Ready;
                c.text(32,393,if ready {"[OK] RUST CORE CHECKED"} else {"[..] CHECKING RUST CORE"},1,if ready {GREEN}else{MUTED});
                c.text(32,418,match self.startup {Startup::Ready=>"[OK] PRIVATE STORAGE AVAILABLE",Startup::Checking=>"[..] CHECKING PRIVATE STORAGE",Startup::Failed=>"[!!] INITIALIZATION FAILED"},1,if ready {GREEN}else{RED});
                c.text(32,460,"THIS CHECK DOES NOT LAUNCH MINECRAFT.",1,MUTED);
                if ready { c.button(32,494,336,"CONTINUE",true); }
                if self.startup==Startup::Failed {c.text(32,505,"CLOSE AND REOPEN TO RETRY.",1,RED);}
            }
            Page::Home=>{
                c.text(32,313,"A FRESH START.",3,INK);
                c.rect(32,362,336,146,PANEL);
                c.text(48,382,"INDEPENDENT RUST SHELL",2,GREEN);
                c.text(48,421,"NO INSTANCES CREATED YET.",1,INK);
                c.text(48,447,"GAME INSTALLATION IS NOT AVAILABLE",1,MUTED);
                c.text(48,468,"IN THIS SHELL PREVIEW.",1,MUTED);
                c.text(32,538,"NO DOWNLOADS. NO ACCOUNT TOKENS.",1,MUTED);
                c.text(32,562,"YOUR EXISTING LAUNCHER IS UNTOUCHED.",1,MUTED);
            }
            Page::Status=>{
                c.text(32,313,"BUILD STATUS",3,INK);
                for (n,(text,color)) in [("[OK] RUST UI + NAVIGATION",GREEN),("[OK] INSTANCE / PATH DOMAIN",GREEN),("[OK] APP-PRIVATE STORAGE",GREEN),("[--] DOWNLOADER / AUTH",MUTED),("[--] JVM / GRAPHICS / INPUT BRIDGE",MUTED),("[--] MINECRAFT GAME LAUNCH",MUTED)].iter().enumerate() {c.text(32,373+n*32,text,1,*color);}
                if self.startup!=Startup::Ready {c.rect(32,431,336,19,BG);c.text(32,437,"[!!] PRIVATE STORAGE UNAVAILABLE",1,RED);}
            }
            Page::About=>{
                c.text(32,313,"OUR OWN PATH.",3,INK);
                for (n,line) in ["NEW LAUNCHER CODE WRITTEN IN RUST.","NOT A RESKIN OF THE OLD ANDROID APP.","APPROVED DOORWAY-B LOGO RETAINED.","ANDROID NATIVEACTIVITY IS THE SHELL.","MINECRAFT JAVA STILL NEEDS A JVM.","NO FPS OR GAME COMPATIBILITY CLAIM."].iter().enumerate(){c.text(32,375+n*32,line,1,MUTED);}
            }
        }
        if self.page!=Page::Startup {
            c.button(32,626,108,"HOME",self.page==Page::Home);
            c.button(146,626,108,"STATUS",self.page==Page::Status);
            c.button(260,626,108,"ABOUT",self.page==Page::About);
        }
        c.text(32,710,"Made by ",1,INK);c.text(80,710,"Arif the gamer",1,RED);
        c.text(32,725,"and other developer",1,INK);
        c
    }
}

/// Uniform letterboxing, shared by renderer and pointer input. System insets are
/// reserved by the adapter; points in letterbox bars never activate controls.
#[derive(Debug,Clone,Copy)]
pub struct Viewport { pub x:usize,pub y:usize,pub width:usize,pub height:usize }
impl Viewport {
    pub fn fit(width: usize,height: usize) -> Option<Self> {
        if width==0 || height==0 || width>8192 || height>8192 {return None;}
        let (w,h)=if width*HEIGHT<=height*WIDTH {(width,width*HEIGHT/WIDTH)} else {(height*WIDTH/HEIGHT,height)};
        if w==0||h==0{return None;}
        Some(Self{x:(width-w)/2,y:(height-h)/2,width:w,height:h})
    }
    pub fn point(self,x:f32,y:f32) -> Option<(usize,usize)> {
        if !x.is_finite()||!y.is_finite()||x<self.x as f32||y<self.y as f32||x>=(self.x+self.width) as f32||y>=(self.y+self.height) as f32{return None;}
        Some((((x-self.x as f32)*WIDTH as f32/self.width as f32) as usize,((y-self.y as f32)*HEIGHT as f32/self.height as f32) as usize)).map(|(x,y)|(x.min(WIDTH-1),y.min(HEIGHT-1)))
    }
}

pub struct Canvas { pub pixels:Vec<u32> }
impl Canvas {
    fn rect(&mut self,x:usize,y:usize,w:usize,h:usize,color:u32) {
        for yy in y..y.saturating_add(h).min(HEIGHT) {for xx in x..x.saturating_add(w).min(WIDTH){self.pixels[yy*WIDTH+xx]=color;}}
    }
    fn text(&mut self,x:usize,y:usize,text:&str,scale:usize,color:u32) {
        for (n,ch) in text.chars().enumerate() {
            for (row,bits) in glyph(ch.to_ascii_uppercase()).iter().enumerate(){for col in 0..5 {
                if bits & (1<<(4-col))!=0 {self.rect(x+n*6*scale+col*scale,y+row*scale,scale,scale,color);}
            }}
        }
    }
    fn button(&mut self,x:usize,y:usize,w:usize,label:&str,active:bool){
        self.rect(x,y,w,58,if active{GREEN}else{PANEL});
        self.text(x+(w-label.len()*12)/2,y+22,label,2,if active{BG}else{INK});
    }
    fn logo(&mut self,x:usize,y:usize){
        for yy in 0..96 {for xx in 0..96 {let i=(yy*96+xx)*3;self.pixels[(y+yy)*WIDTH+x+xx]=rgba(LOGO[i],LOGO[i+1],LOGO[i+2]);}}
    }
    pub fn ppm(&self) -> Vec<u8>{
        let mut bytes=format!("P6\n{WIDTH} {HEIGHT}\n255\n").into_bytes();
        for p in &self.pixels {bytes.extend_from_slice(&p.to_le_bytes()[..3]);}bytes
    }
}

// Original compact bitmap alphabet for this minimal software-rendered shell.
fn glyph(c:char)->[u8;7] {
    match c {
        'A'=>[14,17,17,31,17,17,17],'B'=>[30,17,17,30,17,17,30],
        'C'=>[14,17,16,16,16,17,14],'D'=>[30,17,17,17,17,17,30],
        'E'=>[31,16,16,30,16,16,31],'F'=>[31,16,16,30,16,16,16],
        'G'=>[14,17,16,23,17,17,15],'H'=>[17,17,17,31,17,17,17],
        'I'=>[14,4,4,4,4,4,14],'J'=>[7,2,2,2,18,18,12],
        'K'=>[17,18,20,24,20,18,17],'L'=>[16,16,16,16,16,16,31],
        'M'=>[17,27,21,21,17,17,17],'N'=>[17,25,21,19,17,17,17],
        'O'=>[14,17,17,17,17,17,14],'P'=>[30,17,17,30,16,16,16],
        'Q'=>[14,17,17,17,21,18,13],'R'=>[30,17,17,30,20,18,17],
        'S'=>[15,16,16,14,1,1,30],'T'=>[31,4,4,4,4,4,4],
        'U'=>[17,17,17,17,17,17,14],'V'=>[17,17,17,17,17,10,4],
        'W'=>[17,17,17,21,21,27,17],'X'=>[17,17,10,4,10,17,17],
        'Y'=>[17,17,10,4,4,4,4],'Z'=>[31,1,2,4,8,16,31],
        '0'=>[14,17,19,21,25,17,14],'1'=>[4,12,4,4,4,4,14],
        '2'=>[14,17,1,2,4,8,31],'3'=>[30,1,1,14,1,1,30],
        '4'=>[2,6,10,18,31,2,2],'5'=>[31,16,16,30,1,1,30],
        '6'=>[14,16,16,30,17,17,14],'7'=>[31,1,2,4,8,8,8],
        '8'=>[14,17,17,14,17,17,14],'9'=>[14,17,17,15,1,1,14],
        '['=>[14,8,8,8,8,8,14],']'=>[14,2,2,2,2,2,14],
        '-'=>[0,0,0,31,0,0,0],'/'=>[1,1,2,4,8,16,16],
        '.'=>[0,0,0,0,0,6,6],'+'=>[0,4,4,31,4,4,0],
        '!'=>[4,4,4,4,4,0,4],_=>[0;7],
    }
}
