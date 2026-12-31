package com.sleekinstallerreborn.app;
import android.content.*;import android.content.pm.PackageInstaller;import android.app.*;import android.os.Build;import android.net.Uri;import android.provider.DocumentsContract;
public class InstallReceiver extends BroadcastReceiver{
 public void onReceive(Context c,Intent i){
  int st=i.getIntExtra(PackageInstaller.EXTRA_STATUS,-999);
  String msg=i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
  String pkg=i.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME);
  SharedPreferences p0=c.getSharedPreferences("sir",0);
  if(pkg==null||pkg.isEmpty())pkg=p0.getString("pending_session_pkg","");
  if(st==PackageInstaller.STATUS_PENDING_USER_ACTION){
   Intent confirm=i.getParcelableExtra(Intent.EXTRA_INTENT);
   if(confirm!=null){confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    try{c.startActivity(confirm);return;}
    catch(Exception e){msg="INSTALL_BLOCKED: system confirmation could not open ("
      +e.getMessage()+"). If the system installer is stopped, restore it in "
      +"Settings or use Root mode.";st=PackageInstaller.STATUS_FAILURE;}}
   else return;
  }
  boolean ok=st==PackageInstaller.STATUS_SUCCESS;
  SharedPreferences p=p0;
  String verb=p.getString("pending_session_verb","Installed");
  String result=(ok?verb+" ":"Install failed ")+(pkg==null?"":pkg)+(msg==null?"":" — "+msg);
  SharedPreferences.Editor ed=p.edit().putString("last_result",result);
  if(p.getBoolean("history_enabled",true)){
   String h=p.getString("history","");
   String[] lines=(System.currentTimeMillis()+"|Session: "+result+"\n"+h).split("\n");
   StringBuilder sb=new StringBuilder();
   for(int k=0;k<Math.min(100,lines.length);k++)if(!lines[k].trim().isEmpty())sb.append(lines[k]).append("\n");
   ed.putString("history",sb.toString());}
  ed.putLong("last_session_time",System.currentTimeMillis())
   .putString("last_session_pkg",pkg==null?"":pkg).putBoolean("last_session_ok",ok)
   .putString("last_session_msg",msg==null?"":msg)
   .remove("pending_session_pkg").remove("pending_session_id").remove("pending_session_verb")
   .remove("pending_session_sha").remove("pending_session_code");
  // Queue removal on success, receiver-side: this fires even if the
  // activity/watchdog is gone (late system-dialog confirm, process
  // death), so an installed package never resurrects in the queue.
  String pendUri=p.getString("pending_session_uri","");
  ed.remove("pending_session_uri");
  if(ok&&!pendUri.isEmpty()){
   StringBuilder keep=new StringBuilder();
   for(String line:p.getString("queue_uris","").split("\n"))
    if(!line.trim().isEmpty()&&!line.trim().equals(pendUri))
     keep.append(line.trim()).append("\n");
   ed.putString("queue_uris",keep.toString())
    .putString("queue_removed_uri",pendUri)
    .putLong("queue_removed_time",System.currentTimeMillis());}
  // Delete-after-install only fires here, on real success — never at commit time.
  String delUri=p.getString("pending_delete_uri",""),delPkg=p.getString("pending_delete_pkg","");
  if(!delUri.isEmpty()&&(pkg==null||delPkg.equals(pkg))){
   ed.remove("pending_delete_uri").remove("pending_delete_pkg");
   if(ok&&p.getBoolean("delete_after",false)){
    try{DocumentsContract.deleteDocument(c.getContentResolver(),Uri.parse(delUri));}catch(Exception e){}
   }
  }
  ed.commit(); // queue removal must survive process death
  if(p.getBoolean("notifications",true)){
   // Same channel, per-package id and fox icon as MainActivity's
   // notifyResult, so the receiver + in-app result replace each
   // other instead of double-notifying for one install.
   NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
   if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("installs","Install results",NotificationManager.IMPORTANCE_DEFAULT));
   Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"installs"):new Notification.Builder(c);
   Intent open=new Intent(c,MainActivity.class);open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   int nid=MainActivity.notifyId(pkg);
   PendingIntent pi=PendingIntent.getActivity(c,nid,open,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
   String title=(ok?"\u2713 "+verb+" ":"\u2717 Install failed ")+(pkg==null?"":pkg);
   nm.notify(nid,b.setSmallIcon(R.drawable.ic_stat_fox).setContentTitle(title)
    .setContentText(result).setStyle(new Notification.BigTextStyle().bigText(result))
    .setAutoCancel(true).setContentIntent(pi).build());
  }
 }
}
