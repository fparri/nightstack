package it.nightstack.camera;

import android.content.ContentResolver;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.IOException;

/** Preserve reference-shot metadata, deliberately excluding GPS and vendor maker notes. */
final class ExifMetadata {
    static void copy(ContentResolver resolver,Uri target,File reference,int width,int height)throws IOException{
        ExifInterface source=new ExifInterface(reference.getAbsolutePath());
        try(ParcelFileDescriptor fd=resolver.openFileDescriptor(target,"rw")){
            if(fd==null)throw new IOException("EXIF: file descriptor unavailable");ExifInterface out=new ExifInterface(fd.getFileDescriptor());
            String[] keys={"Make","Model","LensMake","LensModel","DateTime","DateTimeOriginal","DateTimeDigitized","OffsetTime","OffsetTimeOriginal","OffsetTimeDigitized","SubSecTime","SubSecTimeOriginal","SubSecTimeDigitized","ExposureTime","FNumber","PhotographicSensitivity","ISOSpeedRatings","FocalLength","FocalLengthIn35mmFilm","ExposureBiasValue","WhiteBalance","Flash","MeteringMode"};
            for(String key:keys){String value=source.getAttribute(key);if(value!=null)out.setAttribute(key,value);}
            out.setAttribute("ColorSpace","1");out.setAttribute(ExifInterface.TAG_ORIENTATION,"1");out.setAttribute(ExifInterface.TAG_IMAGE_WIDTH,Integer.toString(width));out.setAttribute(ExifInterface.TAG_IMAGE_LENGTH,Integer.toString(height));out.setAttribute(ExifInterface.TAG_PIXEL_X_DIMENSION,Integer.toString(width));out.setAttribute(ExifInterface.TAG_PIXEL_Y_DIMENSION,Integer.toString(height));out.setAttribute(ExifInterface.TAG_SOFTWARE,"NightStack 1.0.0-rc12-b");out.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION,"Multi-frame fusion; exposure metadata describes the reference frame.");out.saveAttributes();
        }
    }
}
