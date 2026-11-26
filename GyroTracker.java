package it.nightstack.camera;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/** Approximate handset motion during Camera1 callback windows, not sensor exposure timestamps. */
final class GyroTracker implements SensorEventListener {
    private final SensorManager manager;private final Sensor gyro;private long last;private double integral;private int samples;private float speed;
    GyroTracker(Context context){manager=(SensorManager)context.getSystemService(Context.SENSOR_SERVICE);gyro=manager==null?null:manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);}
    boolean available(){return gyro!=null;}
    void start(){last=0;speed=0;if(gyro!=null)manager.registerListener(this,gyro,SensorManager.SENSOR_DELAY_GAME);}
    void stop(){if(manager!=null)manager.unregisterListener(this);last=0;}
    void begin(){integral=0;samples=0;}
    double degrees(){return samples>=2?Math.toDegrees(integral):Double.NaN;}
    boolean stable(){return gyro!=null&&last!=0&&speed<.12f;}
    @Override public void onSensorChanged(SensorEvent e){float[] v=e.values;float next=(float)Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]);if(last!=0&&e.timestamp>last&&e.timestamp-last<200000000L){integral+=(next+speed)*.5*(e.timestamp-last)*1e-9;samples++;}speed=next;last=e.timestamp;}
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
}
