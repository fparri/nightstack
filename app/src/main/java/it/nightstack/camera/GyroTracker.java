package it.nightstack.camera;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/** Handset motion and timestamped gyroscope history. */
final class GyroTracker implements SensorEventListener {
    final GyroWindow history=new GyroWindow();
    private final SensorManager manager;private final Sensor gyro,gravity;private float roll=Float.NaN;private long last;private double integral;private int samples;private float speed;
    GyroTracker(Context context){manager=(SensorManager)context.getSystemService(Context.SENSOR_SERVICE);gyro=manager==null?null:manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);gravity=manager==null?null:manager.getDefaultSensor(Sensor.TYPE_GRAVITY);}
    boolean available(){return gyro!=null;}
    float roll(){return roll;} boolean levelAvailable(){return gravity!=null;}
    void start(){history.clear();last=0;speed=0;roll=Float.NaN;if(gyro!=null)manager.registerListener(this,gyro,SensorManager.SENSOR_DELAY_GAME);if(gravity!=null)manager.registerListener(this,gravity,SensorManager.SENSOR_DELAY_UI);}
    void stop(){if(manager!=null)manager.unregisterListener(this);last=0;}
    void begin(){integral=0;samples=0;}
    double degrees(){return samples>=2?Math.toDegrees(integral):Double.NaN;}
    boolean stable(){return gyro!=null&&history.stableAt(android.os.SystemClock.elapsedRealtimeNanos());}
    @Override public void onSensorChanged(SensorEvent e){float[] v=e.values;if(e.sensor==gravity){roll=Math.hypot(v[0],v[1])>2?(float)Math.toDegrees(Math.atan2(v[0],v[1])):Float.NaN;return;}float next=(float)Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]);if(last!=0&&e.timestamp>last&&e.timestamp-last<200000000L){integral+=(next+speed)*.5*(e.timestamp-last)*1e-9;samples++;}history.add(e.timestamp,v[0],v[1],v[2]);speed=next;last=e.timestamp;}
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
}
