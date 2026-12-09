package com.farika.soundflow;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Read-only APK provider restricted strictly to cacheDir/updates/*.apk. */
public final class UpdateApkProvider extends ContentProvider {
 static Uri uriFor(Context c,String fileName){
  return new Uri.Builder().scheme("content").authority(c.getPackageName()+".updates").appendPath(fileName).build();
 }
 private File resolveFile(Uri uri)throws FileNotFoundException{
  Context c=getContext();
  if(c==null||uri==null)throw new FileNotFoundException();
  String name=uri.getLastPathSegment();
  if(name==null||!name.matches("[A-Za-z0-9._-]{1,80}\\.apk"))throw new FileNotFoundException("Invalid APK name");
  File dir=new File(c.getCacheDir(),"updates");
  File target=new File(dir,name);
  try{
   String rootPath=dir.getCanonicalPath()+File.separator;
   String targetPath=target.getCanonicalPath();
   if(!targetPath.startsWith(rootPath)||!target.isFile())throw new FileNotFoundException();
  }catch(IOException e){throw new FileNotFoundException();}
  return target;
 }
 @Override public boolean onCreate(){return true;}
 @Override public String getType(Uri uri){return "application/vnd.android.package-archive";}
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  if(mode!=null&&!mode.equals("r"))throw new SecurityException("Read-only provider");
  return ParcelFileDescriptor.open(resolveFile(uri),ParcelFileDescriptor.MODE_READ_ONLY);
 }
 @Override public Cursor query(Uri uri,String[] projection,String selection,String[] selectionArgs,String sortOrder){
  try{
   File f=resolveFile(uri);
   String[] cols=projection!=null&&projection.length>0?projection:new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
   MatrixCursor cursor=new MatrixCursor(cols,1);
   Object[] row=new Object[cols.length];
   for(int i=0;i<cols.length;i++){
    if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]=f.getName();
    else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();
   }
   cursor.addRow(row);
   return cursor;
  }catch(FileNotFoundException e){return new MatrixCursor(new String[0],0);}
 }
 @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
 @Override public int delete(Uri uri,String selection,String[] selectionArgs){throw new UnsupportedOperationException();}
 @Override public int update(Uri uri,ContentValues values,String selection,String[] selectionArgs){throw new UnsupportedOperationException();}
}
