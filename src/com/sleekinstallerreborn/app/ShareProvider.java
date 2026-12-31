package com.sleekinstallerreborn.app;
import android.content.*;import android.database.*;import android.net.Uri;import android.os.*;
import java.io.*;
public class ShareProvider extends ContentProvider{
 public boolean onCreate(){return true;}
 public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  String name=uri.getLastPathSegment();
  if(name==null||name.contains("/")||name.contains(".."))throw new FileNotFoundException("bad name");
  File f=new File(new File(getContext().getCacheDir(),"share"),name);
  if(!f.exists())throw new FileNotFoundException(name);
  return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);}
 public String getType(Uri uri){return "application/vnd.android.package-archive";}
 public Cursor query(Uri u,String[] p,String s,String[] a,String o){return null;}
 public Uri insert(Uri u,ContentValues v){return null;}
 public int delete(Uri u,String s,String[] a){return 0;}
 public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
}
