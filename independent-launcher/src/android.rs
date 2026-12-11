//! Minimal Android NativeActivity adapter. UI and state stay in Rust.
//! Platform ABI declarations below describe Android NDK APIs, not copied launcher code.
//! All activity/looper callbacks execute on Android's main thread; no worker owns State.
use crate::shell::{Page, Shell, Viewport, HEIGHT, WIDTH};
use std::ffi::{c_char,c_int,c_void,CStr};
use std::panic::{catch_unwind,AssertUnwindSafe};
use std::ptr;

#[repr(C)]
struct Activity {
    callbacks:*mut Callbacks, vm:*mut c_void, env:*mut c_void, clazz:*mut c_void,
    internal_data_path:*const c_char, external_data_path:*const c_char, sdk_version:i32,
    instance:*mut c_void, asset_manager:*mut c_void, obb_path:*const c_char,
}
type Lifecycle=Option<unsafe extern "C" fn(*mut Activity)>;
type WindowCallback=Option<unsafe extern "C" fn(*mut Activity,*mut c_void)>;
#[repr(C)]
struct Callbacks {
    start:Lifecycle,resume:Lifecycle,
    save:Option<unsafe extern "C" fn(*mut Activity,*mut usize)->*mut c_void>,
    pause:Lifecycle,stop:Lifecycle,destroy:Lifecycle,
    focus:Option<unsafe extern "C" fn(*mut Activity,c_int)>,
    window_created:WindowCallback,window_resized:WindowCallback,window_redraw:WindowCallback,window_destroyed:WindowCallback,
    input_created:WindowCallback,input_destroyed:WindowCallback,
    content:Option<unsafe extern "C" fn(*mut Activity,*const Rect)>,
    configuration:Lifecycle,low_memory:Lifecycle,
}
#[repr(C)]
#[derive(Clone,Copy,Default)]
struct Rect {left:i32,top:i32,right:i32,bottom:i32}
#[repr(C)]
struct WindowBuffer {width:i32,height:i32,stride:i32,format:i32,bits:*mut c_void,reserved:[u32;6]}

// Match NDK layout on each supported pointer width. CI also checks these against C headers.
const _: () = {
    let p=std::mem::size_of::<*mut c_void>();
    assert!(std::mem::size_of::<Activity>()==10*p);
    assert!(std::mem::size_of::<Callbacks>()==16*p);
    assert!(std::mem::offset_of!(Activity,instance)==7*p);
    assert!(std::mem::offset_of!(Callbacks,window_created)==7*p);
    assert!(std::mem::offset_of!(Callbacks,input_created)==11*p);
    assert!(std::mem::size_of::<WindowBuffer>()==40+p);
    assert!(std::mem::offset_of!(WindowBuffer,bits)==16);
};

#[link(name="android")]
extern "C" {
    fn ANativeWindow_setBuffersGeometry(window:*mut c_void,width:i32,height:i32,format:i32)->i32;
    fn ANativeWindow_lock(window:*mut c_void,buffer:*mut WindowBuffer,dirty:*mut Rect)->i32;
    fn ANativeWindow_unlockAndPost(window:*mut c_void)->i32;
    fn ALooper_forThread()->*mut c_void;
    fn AInputQueue_attachLooper(queue:*mut c_void,looper:*mut c_void,ident:c_int,callback:Option<unsafe extern "C" fn(c_int,c_int,*mut c_void)->c_int>,data:*mut c_void);
    fn AInputQueue_detachLooper(queue:*mut c_void);
    fn AInputQueue_getEvent(queue:*mut c_void,event:*mut *mut c_void)->i32;
    fn AInputQueue_preDispatchEvent(queue:*mut c_void,event:*mut c_void)->i32;
    fn AInputQueue_finishEvent(queue:*mut c_void,event:*mut c_void,handled:c_int);
    fn AInputEvent_getType(event:*const c_void)->i32;
    fn AMotionEvent_getAction(event:*const c_void)->i32;
    fn AMotionEvent_getX(event:*const c_void,index:usize)->f32;
    fn AMotionEvent_getY(event:*const c_void,index:usize)->f32;
    fn AKeyEvent_getKeyCode(event:*const c_void)->i32;
    fn AKeyEvent_getAction(event:*const c_void)->i32;
}
#[link(name="log")]
extern "C" {fn __android_log_write(priority:c_int,tag:*const c_char,text:*const c_char)->c_int;}
fn log(message:&'static [u8]) {
    // Only compile-time, NUL-terminated messages; never user paths/tokens.
    unsafe {__android_log_write(4,c"BLauncherRust".as_ptr(),message.as_ptr().cast());}
}
fn guarded(f:impl FnOnce()) {
    if catch_unwind(AssertUnwindSafe(f)).is_err(){log(b"Rust callback recovered from panic\0");}
}

struct State {
    shell:Shell,window:*mut c_void,queue:*mut c_void,content:Option<Rect>,viewport:Option<Viewport>,
    initialized:bool,storage_ready:bool,back_handled:bool,
}
impl State {
    fn new()->Self {Self{shell:Shell::default(),window:ptr::null_mut(),queue:ptr::null_mut(),content:None,viewport:None,initialized:false,storage_ready:false,back_handled:false}}
    unsafe fn draw(&mut self) {
        if self.window.is_null(){return;}
        let mut buffer:WindowBuffer=std::mem::zeroed();
        if ANativeWindow_lock(self.window,&mut buffer,ptr::null_mut())!=0{return;}
        // Always unlock, including if an allocation or renderer panics.
        struct Unlock(*mut c_void);
        impl Drop for Unlock {fn drop(&mut self){unsafe{ANativeWindow_unlockAndPost(self.0);}}}
        let _unlock=Unlock(self.window);
        if buffer.width<=0||buffer.height<=0||buffer.width>8192||buffer.height>8192||buffer.stride<buffer.width||buffer.stride>16384||buffer.format!=1||buffer.bits.is_null(){self.viewport=None;return;}
        let (w,h,stride)=(buffer.width as usize,buffer.height as usize,buffer.stride as usize);
        let area=self.content.unwrap_or(Rect{left:0,top:0,right:w as i32,bottom:h as i32});
        let left=area.left.clamp(0,w as i32) as usize;
        let top=area.top.clamp(0,h as i32) as usize;
        let right=area.right.clamp(left as i32,w as i32) as usize;
        let bottom=area.bottom.clamp(top as i32,h as i32) as usize;
        let Some(mut view)=Viewport::fit(right-left,bottom-top) else {self.viewport=None;return;};
        view.x+=left;view.y+=top;self.viewport=Some(view);
        let canvas=self.shell.render();
        // Android owns the locked buffer and promises stride*height writable RGBA pixels.
        let pixels=std::slice::from_raw_parts_mut(buffer.bits.cast::<u32>(),stride*h);
        for y in 0..h {for x in 0..w {pixels[y*stride+x]=u32::from_le_bytes([0,30,21,255]);}}
        for y in 0..view.height {for x in 0..view.width {
            pixels[(view.y+y)*stride+view.x+x]=canvas.pixels[(y*HEIGHT/view.height)*WIDTH+x*WIDTH/view.width];
        }}
    }
}
unsafe fn state(activity:*mut Activity)->Option<&'static mut State> {
    if activity.is_null(){return None;}((*activity).instance as *mut State).as_mut()
}

#[no_mangle]
unsafe extern "C" fn ANativeActivity_onCreate(activity:*mut Activity,_saved:*mut c_void,_size:usize) {
    guarded(||{
        if activity.is_null()||(*activity).callbacks.is_null(){return;}
        let mut s=Box::new(State::new());
        // App-private path supplied by Android for this new package, never old launcher storage.
        s.storage_ready=if (*activity).internal_data_path.is_null(){false}else{
            CStr::from_ptr((*activity).internal_data_path).to_str().ok().filter(|p|std::path::Path::new(p).is_absolute()).map(|p|{
                let root=std::path::Path::new(p).join("rust-shell");
                std::fs::create_dir_all(root.join("instances")).is_ok()
            }).unwrap_or(false)
        };
        (*activity).instance=Box::into_raw(s).cast();
        let cb=&mut *(*activity).callbacks;
        cb.resume=Some(redraw);cb.destroy=Some(destroy);cb.focus=Some(focus);
        cb.window_created=Some(window_created);cb.window_resized=Some(window_redraw);cb.window_redraw=Some(window_redraw);cb.window_destroyed=Some(window_destroyed);
        cb.input_created=Some(input_created);cb.input_destroyed=Some(input_destroyed);
        cb.content=Some(content);cb.configuration=Some(redraw);
        log(b"NativeActivity Rust shell created\0");
    });
}
unsafe extern "C" fn redraw(a:*mut Activity){guarded(||{if let Some(s)=state(a){s.draw();}});}
unsafe extern "C" fn focus(a:*mut Activity,_focus:c_int){redraw(a);}
unsafe extern "C" fn window_created(a:*mut Activity,w:*mut c_void){guarded(||{
    if let Some(s)=state(a){
        s.window=w;s.content=None;
        if !w.is_null(){ANativeWindow_setBuffersGeometry(w,0,0,1);}
        s.draw(); // A genuine checking frame, with no artificial minimum display time.
        if !s.initialized {s.shell.initialize(s.storage_ready);s.initialized=true;}
        s.draw();log(b"Rust shell window initialized\0");
    }
});}
unsafe extern "C" fn window_redraw(a:*mut Activity,w:*mut c_void){guarded(||{
    if let Some(s)=state(a){if s.window==w{s.draw();}}
});}
unsafe extern "C" fn window_destroyed(a:*mut Activity,w:*mut c_void){guarded(||{
    if let Some(s)=state(a){if s.window==w{s.window=ptr::null_mut();s.viewport=None;s.content=None;}}
});}
unsafe extern "C" fn content(a:*mut Activity,rect:*const Rect){guarded(||{
    if let Some(s)=state(a){s.content=rect.as_ref().copied();s.draw();}
});}
unsafe extern "C" fn input_created(a:*mut Activity,q:*mut c_void){guarded(||{
    if let Some(s)=state(a){
        if !s.queue.is_null(){AInputQueue_detachLooper(s.queue);}
        s.queue=q;
        let looper=ALooper_forThread();
        if !q.is_null()&&!looper.is_null(){AInputQueue_attachLooper(q,looper,0,Some(input),(*a).instance);}
    }
});}
unsafe extern "C" fn input_destroyed(a:*mut Activity,q:*mut c_void){guarded(||{
    if let Some(s)=state(a){if s.queue==q&&!q.is_null(){AInputQueue_detachLooper(q);s.queue=ptr::null_mut();}}
});}
unsafe extern "C" fn input(_fd:c_int,_events:c_int,data:*mut c_void)->c_int {
    guarded(||{
        let Some(s)=(data as *mut State).as_mut() else{return;};
        if s.queue.is_null(){return;}
        let mut event=ptr::null_mut();
        while AInputQueue_getEvent(s.queue,&mut event)>=0 {
            if AInputQueue_preDispatchEvent(s.queue,event)!=0{continue;}
            // Finish each event even if Rust event handling panics.
            let handled=catch_unwind(AssertUnwindSafe(||{
                if AInputEvent_getType(event)==2 {
                    if AMotionEvent_getAction(event)&255==1 {
                        if let Some((x,y))=s.viewport.and_then(|v|v.point(AMotionEvent_getX(event,0),AMotionEvent_getY(event,0))) {let old=s.shell.page;s.shell.tap(x,y);s.draw();
                            if old!=s.shell.page {match s.shell.page {Page::Home=>log(b"Rust shell page HOME\0"),Page::Status=>log(b"Rust shell page STATUS\0"),Page::About=>log(b"Rust shell page ABOUT\0"),Page::Startup=>{}}}}
                    }
                    return 1;
                }
                if AInputEvent_getType(event)==1 && AKeyEvent_getKeyCode(event)==4 {
                    if AKeyEvent_getAction(event)==0 {s.back_handled=s.shell.back();if s.back_handled{s.draw();}}
                    return i32::from(s.back_handled);
                }
                0
            })).unwrap_or(0);
            AInputQueue_finishEvent(s.queue,event,handled);
        }
    });
    1 // Remain registered until input queue destruction/detach.
}
unsafe extern "C" fn destroy(a:*mut Activity){guarded(||{
    if a.is_null()||(*a).instance.is_null(){return;}
    let mut s=Box::from_raw((*a).instance as *mut State);
    (*a).instance=ptr::null_mut();
    if !s.queue.is_null(){AInputQueue_detachLooper(s.queue);s.queue=ptr::null_mut();}
    s.window=ptr::null_mut(); // Borrowed window, never release an unacquired reference.
    log(b"NativeActivity Rust shell destroyed\0");
});}
