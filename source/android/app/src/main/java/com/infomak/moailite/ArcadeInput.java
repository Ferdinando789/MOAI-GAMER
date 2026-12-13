package com.infomak.moailite;
import android.view.*;
import java.util.*;

/** Bind actual controller events in arrival order. Remotes never reserve a player slot. */
final class ArcadeInput {
    interface Sink {void send(int player,int mask);}
    interface DrivingSink {void send(int player,int mask,float wheel,float gas,float brake);}
    private final Sink sink;
    private final DrivingSink driving;
    private final boolean flippers;
    private final boolean superPinball;
    private final Map<Integer,Integer> devices=new LinkedHashMap<>();
    private final Map<Long,Integer> keys=new HashMap<>();
    private final Map<Integer,Integer> pedals=new HashMap<>();
    private final Map<Integer,Axes> axes=new HashMap<>();
    private final int[] touch={0,0};
    private static final class Axes {int mask;float wheel,gas,brake;}
    ArcadeInput(Sink sink){this(sink,null);}
    ArcadeInput(Sink sink,DrivingSink driving){this(sink,driving,null);}
    ArcadeInput(Sink sink,DrivingSink driving,String filename){this.sink=sink;this.driving=driving;this.flippers=pinballTriggers(filename);this.superPinball=superPinball(filename);}
    static boolean flipperJack(String filename){return "flipjack.zip".equalsIgnoreCase(filename);}
    static boolean superPinball(String filename){return "spbactn.zip".equalsIgnoreCase(filename)||"spbactnj.zip".equalsIgnoreCase(filename)||"spbactnp.zip".equalsIgnoreCase(filename);}
    static boolean pinballTriggers(String filename){return flipperJack(filename)||superPinball(filename);}
    static boolean isPadEvent(KeyEvent event){InputDevice d=event.getDevice();if(d!=null){String n=d.getName().toLowerCase(Locale.ROOT);if(n.contains("remote")||n.contains("control remoto")||n.contains("cec"))return false;}return (event.getSource()&InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD||(event.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK||isPad(event.getDevice());}
    private static boolean isPad(InputDevice d){if(d==null)return false;String n=d.getName().toLowerCase(Locale.ROOT);if(n.contains("remote")||n.contains("control remoto")||n.contains("cec"))return false;return (d.getSources()&InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD||(d.getSources()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK;}
    int bind(int id,boolean controller){if(!controller)return 0;Integer p=devices.get(id);if(p==null){Set<Integer> used=new HashSet<>(devices.values());p=!used.contains(0)?0:!used.contains(1)?1:-1;devices.put(id,p);}return p;}
    private int player(int id){Integer p=devices.get(id);return p==null?0:p;}
    void removeDevice(int id){int p=player(id);for(Long token:new ArrayList<>(keyDevices.keySet()))if(keyDevices.get(token)==id){keys.remove(token);keyDevices.remove(token);}
        pedals.remove(id);axes.remove(id);devices.remove(id);if(p>=0)send(p);}
    static int bit(int key){switch(key){
        case KeyEvent.KEYCODE_BUTTON_11:case KeyEvent.KEYCODE_DPAD_UP:return 1;
        case KeyEvent.KEYCODE_BUTTON_12:case KeyEvent.KEYCODE_DPAD_DOWN:return 2;
        case KeyEvent.KEYCODE_BUTTON_13:case KeyEvent.KEYCODE_DPAD_LEFT:return 4;
        case KeyEvent.KEYCODE_BUTTON_14:case KeyEvent.KEYCODE_DPAD_RIGHT:return 8;
        case KeyEvent.KEYCODE_BUTTON_7:case KeyEvent.KEYCODE_BUTTON_9:case KeyEvent.KEYCODE_BUTTON_SELECT:return 16;
        case KeyEvent.KEYCODE_BUTTON_8:case KeyEvent.KEYCODE_BUTTON_10:case KeyEvent.KEYCODE_BUTTON_START:return 32;
        case KeyEvent.KEYCODE_BUTTON_3:case KeyEvent.KEYCODE_BUTTON_X:return 64;
        case KeyEvent.KEYCODE_BUTTON_4:case KeyEvent.KEYCODE_BUTTON_Y:return 128;
        case KeyEvent.KEYCODE_BUTTON_L1:case KeyEvent.KEYCODE_BUTTON_5:case KeyEvent.KEYCODE_BUTTON_6:case KeyEvent.KEYCODE_BUTTON_R1:return 256;
        case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_BUTTON_1:case KeyEvent.KEYCODE_BUTTON_A:return 512;
        case KeyEvent.KEYCODE_BUTTON_2:case KeyEvent.KEYCODE_BUTTON_B:return 1024;
        case KeyEvent.KEYCODE_BUTTON_L2:case KeyEvent.KEYCODE_BUTTON_R2:return 2048;
        default:return 0;
    }}
    boolean key(KeyEvent e){
        int bit=e.getKeyCode()==KeyEvent.KEYCODE_MENU&&isPadEvent(e)?32:bit(e.getKeyCode());
        if(flippers){if(e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_L2)bit=512;else if(e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_R2)bit=1024;}
        // Super Pinball Action: fire 1/2 are flippers; fire 3/4 launch or shake.
        // Runner masks 512/1024 -> libretro B/A, and 64/128 -> Y/X.
        if(superPinball){if(e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_A||e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_1||e.getKeyCode()==KeyEvent.KEYCODE_DPAD_CENTER||e.getKeyCode()==KeyEvent.KEYCODE_ENTER)bit=64;else if(e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_B||e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_2)bit=128;}
        if(bit==0||e.getAction()!=KeyEvent.ACTION_DOWN&&e.getAction()!=KeyEvent.ACTION_UP)return false;
        int id=e.getDeviceId(),p=bind(id,isPadEvent(e));if(p<0)return true;
        // Track actual key codes independently: A and OK (or two keys sharing an action) cannot release each other.
        long token=((long)id<<32)|(e.getKeyCode()&0xffffffffL);if(e.getAction()==KeyEvent.ACTION_DOWN)keys.put(token,bit);else keys.remove(token);
        // Device id is stored separately from the key token, avoiding collisions between controller actions.
        keyDevices.put(token,id);
        int pedal=e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_R2?1:e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_L2?2:0;
        if(pedal!=0){int value=pedals.getOrDefault(id,0);pedals.put(id,e.getAction()==KeyEvent.ACTION_DOWN?value|pedal:value&~pedal);}
        send(p);return true;
    }
    private final Map<Long,Integer> keyDevices=new HashMap<>();
    boolean motion(MotionEvent e){
        if((e.getSource()&InputDevice.SOURCE_CLASS_JOYSTICK)==0||e.getActionMasked()!=MotionEvent.ACTION_MOVE)return false;
        int p=bind(e.getDeviceId(),true);if(p<0)return true;
        Axes a=new Axes();float x=center(e,e.getAxisValue(MotionEvent.AXIS_X),MotionEvent.AXIS_X),y=center(e,e.getAxisValue(MotionEvent.AXIS_Y),MotionEvent.AXIS_Y);
        float hatX=e.getAxisValue(MotionEvent.AXIS_HAT_X),hatY=e.getAxisValue(MotionEvent.AXIS_HAT_Y);if(Math.abs(hatX)>.4f)x=hatX;if(Math.abs(hatY)>.4f)y=hatY;
        a.wheel=x;a.gas=Math.max(trigger(e,MotionEvent.AXIS_RTRIGGER),trigger(e,MotionEvent.AXIS_GAS));a.brake=Math.max(trigger(e,MotionEvent.AXIS_LTRIGGER),trigger(e,MotionEvent.AXIS_BRAKE));
        a.mask=(y<-.4f?1:y>.4f?2:0)|(x<-.4f?4:x>.4f?8:0);
        if(flippers){if(a.brake>.5f)a.mask|=512;if(a.gas>.5f)a.mask|=1024;}
        else if(Math.max(a.gas,a.brake)>.5f)a.mask|=2048;
        axes.put(e.getDeviceId(),a);send(p);return true;
    }
    private static float center(MotionEvent e,float value,int axis){InputDevice d=e.getDevice();InputDevice.MotionRange range=d==null?null:d.getMotionRange(axis,e.getSource());float dead=Math.max(.12f,range==null?0:range.getFlat());if(Math.abs(value)<=dead)return 0;return Math.max(-1,Math.min(1,(Math.abs(value)-dead)/(1-dead)))*Math.signum(value);}
    private static float trigger(MotionEvent e,int axis){float value=e.getAxisValue(axis);InputDevice d=e.getDevice();InputDevice.MotionRange r=d==null?null:d.getMotionRange(axis,e.getSource());if(r!=null&&r.getMin()<0&&r.getMax()>r.getMin())value=(value-r.getMin())/(r.getMax()-r.getMin());return Math.max(0,Math.min(1,value));}
    void touch(int bit,boolean on){touch[0]=on?touch[0]|bit:touch[0]&~bit;send(0);}
    void clear(){keys.clear();keyDevices.clear();pedals.clear();axes.clear();Arrays.fill(touch,0);send(0);send(1);}
    private void send(int p){
        int mask=touch[p],keyMask=touch[p];float wheel=0,gas=0,stop=0;
        for(Map.Entry<Long,Integer> key:keys.entrySet())if(player(keyDevices.getOrDefault(key.getKey(),-1))==p){mask|=key.getValue();keyMask|=key.getValue();}
        for(Map.Entry<Integer,Axes> entry:axes.entrySet())if(player(entry.getKey())==p){Axes a=entry.getValue();mask|=a.mask;if(Math.abs(a.wheel)>Math.abs(wheel))wheel=a.wheel;gas=Math.max(gas,a.gas);stop=Math.max(stop,a.brake);}
        for(Map.Entry<Integer,Integer> e:pedals.entrySet())if(player(e.getKey())==p){if((e.getValue()&1)!=0)gas=1;if((e.getValue()&2)!=0)stop=1;}
        sink.send(p,mask);
        if(driving!=null){
            if((keyMask&4)!=0&&(keyMask&8)==0)wheel=-1;else if((keyMask&8)!=0&&(keyMask&4)==0)wheel=1;
            if((keyMask&(512|1))!=0||(touch[p]&2048)!=0)gas=1;
            if((keyMask&(1024|2))!=0)stop=1;
            driving.send(p,mask,wheel,gas,stop);
        }
    }
}

