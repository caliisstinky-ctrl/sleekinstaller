package com.sleekinstallerreborn.app;
// Sleek Installer v3.6.2 — category UI polish (Settings/Apps/History/Home).
// — original code/art. v3.5.3 audit finish:
// centered dialog, Poppins Regular only, deduped/wired settings,
// queue/toast/notification on every terminal path. Organization inspired by public
// InstallerX Revived + Universal Installer feature lists; nothing copied.
import android.app.*;import android.content.*;import android.content.pm.*;import android.database.Cursor;
import android.graphics.*;import android.graphics.drawable.*;import android.net.Uri;import android.os.*;
import android.provider.*;import android.view.*;import android.widget.*;
import java.io.*;import java.util.*;import java.util.zip.*;import java.security.MessageDigest;
import org.json.*;

public class MainActivity extends Activity{
 static final String VER="v3.6.2";
 static final String[] THEMES={"Sleek","Phantom Violet AMOLED","Nuage Serif Mono","Grid Glass","Terminal","Text List","Neutral Dark","Midnight Blue","Ember Dark"};
 SharedPreferences p; LinearLayout root,content; TextView status;
 Handler handler=new Handler(Looper.getMainLooper()); int hue=0,tab=0,subTab=0;
 boolean restoredQueue=false,batchRunning=false,biometricOk=false; Job pendingObbJob=null;
 // v2.4 double-open guards: one analysis per uri, one sheet, debounced intents
 final Set<String> analyzing=new HashSet<>(),installingKeys=new HashSet<>();
 final Map<String,Boolean> analyzingWantSheet=new HashMap<>();
 ScrollView mainScroll=null;
 Button sheetInstallBtn=null,sheetQueueBtn=null,sheetCancelBtn=null,sheetDoneBtn=null,sheetOpenBtn=null;
 ProgressBar sheetProg=null; TextView sheetState=null;
 String lastIntentSig=""; long lastIntentAt=0,lastSheetAt=0; String lastSheetKey="";
 Dialog activeSheet=null; Job activeSheetJob=null; boolean sheetInstalling=false,sheetSucceeded=false;
 java.util.function.Consumer<String> installPhase=null; // Universal-style in-sheet progress
 volatile String lastPhase="";volatile long installStartedAt=0;
 void phase(String t){lastPhase=t;java.util.function.Consumer<String> c=installPhase;if(c!=null)runOnUiThread(()->c.accept(t));}
 // Elapsed ticker: pm/session installs can sit silent inside Android for
 // a while; a ticking phase line proves it is working, not stuck.
 void startInstallTicker(String ik){installStartedAt=System.currentTimeMillis();
  new Thread(()->{while(true){try{Thread.sleep(1000);}catch(Exception e){return;}
   synchronized(installingKeys){if(!installingKeys.contains(ik))return;}
   java.util.function.Consumer<String> c=installPhase;if(c==null)continue;
   long secs=(System.currentTimeMillis()-installStartedAt)/1000;
   if(secs>=2){String t=lastPhase+" · "+secs+"s";runOnUiThread(()->c.accept(t));}}}).start();}
 String jobKey(Job j){return j==null?"":(j.sha!=null&&!j.sha.isEmpty()?j.sha:(j.uri==null?j.pkg:j.uri.toString()));}
 Job queueFind(Uri uri,String sha){for(Job q:queue){
   if(uri!=null&&q.uri!=null&&q.uri.toString().equals(uri.toString()))return q;
   if(sha!=null&&!sha.isEmpty()&&sha.equals(q.sha))return q;}return null;}
 // Success ALWAYS leaves the queue (Cali, Dec 30) — match by identity,
 // URI, SHA, or same package+versionCode, not just object identity: the
 // sheet job, a restored job and a duplicate entry can be different
 // objects for the same file, and identity-only removal left it queued.
 boolean sameQueued(Job a,Job b){if(a==b)return true;if(a==null||b==null)return false;
  if(a.uri!=null&&b.uri!=null&&a.uri.toString().equals(b.uri.toString()))return true;
  if(a.sha!=null&&!a.sha.isEmpty()&&a.sha.equals(b.sha))return true;
  return a.pkg!=null&&a.pkg.equals(b.pkg)&&a.versionCode!=0&&a.versionCode==b.versionCode;}
 boolean removeFromQueue(Job j){boolean removed=false;
  for(Job q:new ArrayList<>(queue))if(sameQueued(q,j)){queue.remove(q);removed=true;}
  if(removed)saveQueueUris();return removed;}
 // Late success reconciliation: the system dialog can confirm after the
 // 90s watchdog, or while this process was dead. InstallReceiver then
 // strips the URI from queue_uris and leaves a tombstone; pick it up here
 // so the in-memory queue drops the item too, on resume and on Queue open.
 void reconcileQueue(){String gone=p.getString("queue_removed_uri","");
  boolean changed=false;
  if(!gone.isEmpty())for(Job q:new ArrayList<>(queue))
   if(q.uri!=null&&q.uri.toString().equals(gone)){queue.remove(q);changed=true;}
  // Receiver may have succeeded for a package whose URI we never stored
  // (older builds): if the recorded success is newer than this session's
  // queueing and the installed code now matches the queued file, drop it.
  if(p.getBoolean("last_session_ok",false)){
   String lp=p.getString("last_session_pkg","");long lt=p.getLong("last_session_time",0);
   for(Job q:new ArrayList<>(queue)){if(!q.pkg.equals(lp))continue;
    refreshInstalled(q);
    if((lt>q.queuedAt||q.restored)&&q.installedCode==q.versionCode&&q.versionCode!=0){
     queue.remove(q);changed=true;}}}
  if(changed)saveQueueUris();}
 static class Part{String name;File file;long size;boolean selected=true,obb=false,base=false;String obbPath="";
  String splitName=null,pkg="",signer="",versionName="";long versionCode=-1;}
 static class Job{Uri uri;String name="",pkg="?",label="?",version="?";List<Part> parts=new ArrayList<>();
  int targetSdk=0,minSdk=0;long versionCode=0,totalSize=0;String[] perms=new String[0];
  String sha="",signerSha="",installedVersion="",riskNotes="",inspect="",manifestStrings="";
  long installedCode=-1;int risk=0,sigMatch=-1;boolean debuggable=false,testOnly=false,downgrade=false,xposed=false;
  Drawable icon;File sourceFile;
  String bundleKind="APK";RomUpdate.Info rom=null; // non-null = ROM/update zip, never queued
  String lastResult="";int lastOk=-1;long lastAt=0;long queuedAt=System.currentTimeMillis();boolean restored=false; // per-item queue result
 }
 List<Job> queue=new ArrayList<>();
 List<ApplicationInfo> appCache=null; String appFilter=""; boolean showSystemApps=false;
 int BG=0xFF000000,BG2=0xFF120A24,CARD=0xFF1A0B26,CARD2=0xFF0D0618,ACC=0xFFA86BFF,
     PINK=0xFFFF6BCE,TEXT=0xFFF5F0FF,MUT=0xFFB8ADD1,LINE=0x40E8B7FF,OK=0xFF34D399,WARN=0xFFFBBF24,
     PRIMARY=0xFFA86BFF,SEL=0xFF1A0F2E,SURFACE=0xFF120A24,LAVENDER=0xFFE8B7FF,RAD=24;
 boolean LOWER=false,SLEEK=true; int FONT=2; //0 serif/mono 1 mono 2 sans
 Typeface POP;
 // Poppins Regular everywhere by default — hierarchy comes from size
 // and color, never a heavier weight (Cali, Dec 30).
 Typeface poppins(boolean bold){if(POP==null){try{
   POP=getResources().getFont(R.font.poppins_regular);
  }catch(Exception e){POP=Typeface.SANS_SERIF;}}
  return POP;}
 void applyPoppins(View v){if(v instanceof TextView){TextView t=(TextView)v;
   boolean bold=t.getTypeface()!=null&&(t.getTypeface().getStyle()&Typeface.BOLD)!=0;
   t.setTypeface(poppins(bold));}
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;
   for(int i=0;i<g.getChildCount();i++)applyPoppins(g.getChildAt(i));}}
 // Install kind: 0 new, 1 update, 2 reinstall (same), 3 downgrade.
 // Pure logic in VersionCompare: code decides when codes differ;
 // equal code falls back to the version name (name-only bumps are
 // Updates, not Reinstalls). Identical name+code stays Reinstall.
 int kind(Job j){return VersionCompare.kind(j.versionCode,j.version,
  j.installedCode,j.installedVersion);}
 String verb(Job j){return new String[]{"Install","Update","Reinstall","Downgrade"}[kind(j)];}
 String verbIng(Job j){return new String[]{"Installing","Updating","Reinstalling","Downgrading"}[kind(j)];}
 String verbDone(Job j){return new String[]{"Installed","Updated","Reinstalled","Downgraded"}[kind(j)];}
 // The single transition line (sheet banner / queue card). Nothing
 // else in the sheet repeats it: no same-version warning, metadata
 // grid shows the new version only.
 String kindLine(Job j){int k=kind(j);
  if(k==0)return "New install  •  "+j.version
   +" ("+VersionCompare.fmtCode(j.versionCode)+")";
  if(j.versionCode==j.installedCode&&k!=2) // name-only change
   return verb(j)+"  •  "+j.installedVersion+"  →  "+j.version
    +"  •  same version code ("+VersionCompare.fmtCode(j.versionCode)+")";
  if(k==2)return "Reinstall  •  "+j.version
   +" ("+VersionCompare.fmtCode(j.versionCode)+")  •  already installed";
  return verb(j)+"  •  "+j.installedVersion
   +" ("+VersionCompare.fmtCode(j.installedCode)+")  →  "+j.version
   +" ("+VersionCompare.fmtCode(j.versionCode)+")";}

 protected void onCreate(Bundle b){super.onCreate(b);p=getSharedPreferences("sir",0);
  // v3.5.8 one-time: Root installs skip the Play Protect verification
  // scan by default. Verified-first root installs sat on "Installing"
  // while the verifier scanned (and flagged Sleek apps then failed and
  // retried, doubling/tripling the wait). The user already picked Root
  // and tapped Install; Settings -> Install options -> Package
  // verification turns verified-first back on.
  if(!p.getBoolean("fast_root_v358",false))
   p.edit().putBoolean("verification",false).putBoolean("fast_root_v358",true).apply();
  if(!p.getBoolean("sleek_glass_v360",false))p.edit().putString("theme","Sleek").putString("ui_style","Phantom Glass").putString("accent","Preset").putBoolean("glass",true).putBoolean("floating_bar",true).putBoolean("sleek_glass_v360",true).apply();
  applyTheme();build();
  if(Build.VERSION.SDK_INT>=33)try{requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);}catch(Exception e){}
  if(b==null)handleIntent(getIntent());restoreQueue();cleanupCache();}
 protected void onResume(){super.onResume();
  int qBefore=queue.size();reconcileQueue();
  if(queue.size()!=qBefore&&(tab==1||tab==0))buildKeepScroll();
  // Installed state goes stale while the system uninstall dialog is up:
  // after uninstalling the old copy, a patched APK must stop warning
  // about a signature mismatch that no longer exists.
  boolean changed=false;
  List<Job> watched=new ArrayList<>(queue);
  if(activeSheetJob!=null&&!watched.contains(activeSheetJob))watched.add(activeSheetJob);
  for(Job j:watched){int oldSig=j.sigMatch;long oldCode=j.installedCode;
   String oldVer=j.installedVersion;
   refreshInstalled(j);
   if(j.sigMatch!=oldSig||j.installedCode!=oldCode
      ||!oldVer.equals(j.installedVersion))changed=true;}
  if(changed&&activeSheetJob!=null&&activeSheet!=null&&activeSheet.isShowing()&&!sheetInstalling){
   Job j=activeSheetJob;try{activeSheet.dismiss();}catch(Exception ignored){}
   handler.postDelayed(()->showInstallPopup(j),350);}
  else if(changed&&tab==1)build();}
 protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleIntent(i);}
 protected void onDestroy(){handler.removeCallbacksAndMessages(null);super.onDestroy();}
 void applyTheme(){
  // v3.4.0: Sleek dark glass is the default. Migrate once from the old
  // default (or no choice); a theme picked afterwards is kept as-is.
  if(!p.getBoolean("sleek_theme_default_v340",false)){
   String cur=p.getString("theme",null);
   if(cur==null||cur.equals("Phantom Violet AMOLED")||cur.equals("Phantom Violet"))
    p.edit().putString("theme","Sleek").putString("accent","Preset")
     .putBoolean("sleek_theme_default_v340",true).apply();
   else p.edit().putBoolean("sleek_theme_default_v340",true).apply();}
  String t=p.getString("theme","Sleek");
  if(t.equals("Phantom Violet"))t="Phantom Violet AMOLED";
  SLEEK=t.equals("Sleek");
  LOWER=false;FONT=0;RAD=4;PINK=0xFFFF6BCE;TEXT=0xFFF5F0FF;OK=0xFF34D399;WARN=0xFFFBBF24;
  SURFACE=0xFF120A24;LAVENDER=0xFFE8B7FF;
  if(SLEEK){BG=0xFF000000;BG2=0xFF120A24;CARD=0xFF1A0B26;CARD2=0xFF0D0618;
   ACC=0xFFA86BFF;PRIMARY=0xFFA86BFF;SEL=0xFF1A0F2E;MUT=0xFFB8ADD1;
   LINE=0x40E8B7FF;RAD=24;FONT=2;}
  else if(t.startsWith("Nuage")){BG=0xFF000000;BG2=0xFF000000;CARD=0xFF050505;CARD2=0xFF000000;ACC=0xFFFFFFFF;PRIMARY=0xFF1A1A1A;SEL=0xFF141414;MUT=0xFF9A9A9A;LINE=0x44FFFFFF;RAD=2;LOWER=true;}
  else if(t.startsWith("Grid")){BG=0xFF05030D;BG2=0xFF0D0620;CARD=0xCC1B1038;CARD2=0x99120A28;ACC=0xFFC4B5FD;PRIMARY=0xFF3B1D7A;SEL=0xFF2A1658;MUT=0xFFB8AEE0;LINE=0x66C4B5FD;RAD=20;FONT=2;}
  else if(t.startsWith("Terminal")){BG=0xFF000000;BG2=0xFF020A05;CARD=0xFF04140A;CARD2=0xFF020A05;ACC=0xFF4ADE80;PRIMARY=0xFF0B2E18;SEL=0xFF08240F;MUT=0xFF7FBF92;LINE=0x444ADE80;RAD=3;FONT=1;LOWER=true;}
  else if(t.startsWith("Text")){BG=0xFF000000;BG2=0xFF050505;CARD=0xFF0A0A0C;CARD2=0xFF050505;ACC=0xFFA78BFA;PRIMARY=0xFF1C1430;SEL=0xFF171221;MUT=0xFFA8A3B8;LINE=0x33FFFFFF;RAD=10;FONT=2;}
  else if(t.contains("Midnight")){BG=0xFF0B0F1A;BG2=0xFF070A12;CARD=0xFF161E30;CARD2=0xFF101827;ACC=0xFF38BDF8;PRIMARY=0xFF12314A;SEL=0xFF12263C;MUT=0xFF93A7C4;LINE=0x4438BDF8;RAD=14;FONT=2;}
  else if(t.contains("Ember")){BG=0xFF140B08;BG2=0xFF0D0705;CARD=0xFF241610;CARD2=0xFF1A100B;ACC=0xFFF97316;PRIMARY=0xFF4A2410;SEL=0xFF331A0E;MUT=0xFFC4A48F;LINE=0x44F97316;RAD=14;FONT=2;}
  else if(t.contains("Neutral")){BG=0xFF101014;BG2=0xFF0B0B0E;CARD=0xFF1C1C22;CARD2=0xFF15151A;ACC=0xFFA78BFA;PRIMARY=0xFF2A2438;SEL=0xFF23202E;MUT=0xFFA9A9B3;LINE=0x33FFFFFF;RAD=14;FONT=2;}
  else{BG=0xFF000000;BG2=0xFF0A0518;CARD=0xFF140B28;CARD2=0xFF0B0618;ACC=0xFFC4B5FD;PRIMARY=0xFF6D28D9;SEL=0xFF2A1658;MUT=0xFFB8AEE0;LINE=0x55C4B5FD;RAD=22;FONT=2;}
  String ac=p.getString("accent","Preset");
  if(ac.equals("Pink"))ACC=0xFFFF6BCE;else if(ac.equals("Blue"))ACC=0xFF38BDF8;
  else if(ac.equals("Green"))ACC=0xFF34D399;else if(ac.equals("Orange"))ACC=0xFFF97316;
  else if(ac.equals("White"))ACC=0xFFF5F0FF;else if(ac.equals("Violet"))ACC=0xFFA86BFF;}
 int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
 GradientDrawable grad(int c1,int c2,int r){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{c1,c2});g.setCornerRadius(dp(r));return g;}
 int corner(){String c=p.getString("corners","Rounded");
  if(SLEEK)return c.equals("Soft")?28:c.equals("Extra round")?34:24;
  return c.equals("Soft")?Math.max(RAD,18):c.equals("Extra round")?34:RAD;}
int pad(){return p.getString("density","Comfortable").equals("Compact")?16:22;}
// Sleek (default): true black, dark violet glass cards (24dp radius),
// pink-to-violet pill buttons, lavender hairlines, fox accent.
String uiStyle(){return p.getString("ui_style","Material");}
GradientDrawable cardBg(){
  boolean phantomGlass=uiStyle().startsWith("Phantom");
  boolean miuix=uiStyle().startsWith("Miuix");
  int top=p.getBoolean("glass",true)?CARD:CARD2;
  if(SLEEK)top=0xCC1A0B26; // translucent Sleek glass over aura
  GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   new int[]{top,SLEEK?0xB30D0618:CARD2});
  int r=SLEEK?corner():Math.min(corner(),16);
  if(miuix)r=Math.min(r,16); // Miuix-like: tighter, flatter corners
  g.setCornerRadius(dp(r));
  g.setStroke(Math.max(1,dp(1)),SLEEK?0x59E8B7FF:((LINE&0x00FFFFFF)|0x22000000));return g;}
 GradientDrawable glassBg(int r){GradientDrawable g=new GradientDrawable();
  if(SLEEK){g.setColor(0xCC120A24);g.setStroke(Math.max(1,dp(1)),0x2EE8B7FF);}
  else g.setColor(0x12FFFFFF);
  g.setCornerRadius(dp(r>=999?999:(SLEEK?Math.min(r,24):Math.min(r,14))));return g;}
 android.graphics.drawable.StateListDrawable pillState(boolean primary){
  android.graphics.drawable.StateListDrawable st=new android.graphics.drawable.StateListDrawable();
  GradientDrawable dis=new GradientDrawable();dis.setColor(0xFF241A3D);
  dis.setStroke(Math.max(1,dp(1)),0x33E8B7FF);dis.setCornerRadius(dp(SLEEK?999:14));
  GradientDrawable pr=pillBg(primary);pr.setAlpha(180);
  st.addState(new int[]{-android.R.attr.state_enabled},dis);
  st.addState(new int[]{android.R.attr.state_pressed},pr);
  st.addState(new int[]{},pillBg(primary));return st;}
 android.content.res.ColorStateList btnTextState(boolean primary){
  int[][] states={{-android.R.attr.state_enabled},{}};
  return new android.content.res.ColorStateList(states,
   new int[]{0xFF8E84AC,primary?0xFFFFFFFF:TEXT});}
 GradientDrawable pillBg(boolean primary){GradientDrawable g;
  if(primary)g=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
   SLEEK?new int[]{PINK,ACC}:new int[]{0xFF5B21B6,0xFF7C3AED});
  else{g=new GradientDrawable();
   if(SLEEK){g.setColor(0xCC120A24);g.setStroke(Math.max(1,dp(1)),0x40E8B7FF);}
   else g.setColor(0x14FFFFFF);}
  g.setCornerRadius(dp(uiStyle().startsWith("Miuix")?16:SLEEK?999:14));return g;}
 GradientDrawable pageBg(){return new GradientDrawable(GradientDrawable.Orientation.TL_BR,SLEEK?new int[]{0xFF1B0733,0xFF000000,0xFF120A24}:new int[]{BG,BG,BG2});}
 View auraView(){View v=new View(this){protected void onDraw(Canvas c){if(!SLEEK)return;
   Paint pt=new Paint(Paint.ANTI_ALIAS_FLAG);float w=getWidth(),h=getHeight();
   pt.setShader(new RadialGradient(w*.88f,h*.02f,w*.75f,new int[]{0x44FF6BCE,0x22A86BFF,0},new float[]{0f,.55f,1f},Shader.TileMode.CLAMP));
   c.drawCircle(w*.88f,h*.02f,w*.75f,pt);
   pt.setShader(new RadialGradient(w*.05f,h*.42f,w*.65f,new int[]{0x33A86BFF,0},new float[]{0f,1f},Shader.TileMode.CLAMP));
   c.drawCircle(w*.05f,h*.42f,w*.65f,pt);pt.setShader(null);}};
  v.setLayoutParams(new FrameLayout.LayoutParams(-1,-1));return v;}
 View orbView(int size){View v=new View(this){protected void onDraw(Canvas c){
   float w=getWidth(),h=getHeight(),cx=w/2f,cy=h/2f,r=Math.min(cx,cy);
   Paint pt=new Paint(Paint.ANTI_ALIAS_FLAG);
   if(SLEEK){ // fox accent: ears, gradient face, lavender muzzle
    pt.setShader(new RadialGradient(cx,cy,r,new int[]{0x55FF6BCE,0x33A86BFF,0},
     new float[]{0f,.6f,1f},Shader.TileMode.CLAMP));c.drawCircle(cx,cy,r,pt);pt.setShader(null);
    Path ear=new Path();
    pt.setColor(ACC);
    ear.moveTo(w*.16f,h*.42f);ear.lineTo(w*.22f,h*.06f);ear.lineTo(w*.44f,h*.30f);ear.close();c.drawPath(ear,pt);
    ear.reset();ear.moveTo(w*.84f,h*.42f);ear.lineTo(w*.78f,h*.06f);ear.lineTo(w*.56f,h*.30f);ear.close();c.drawPath(ear,pt);
    pt.setColor(PINK);
    ear.reset();ear.moveTo(w*.23f,h*.36f);ear.lineTo(w*.26f,h*.16f);ear.lineTo(w*.38f,h*.30f);ear.close();c.drawPath(ear,pt);
    ear.reset();ear.moveTo(w*.77f,h*.36f);ear.lineTo(w*.74f,h*.16f);ear.lineTo(w*.62f,h*.30f);ear.close();c.drawPath(ear,pt);
    Path face=new Path();face.moveTo(w*.14f,h*.36f);face.lineTo(w*.86f,h*.36f);
    face.lineTo(w*.72f,h*.70f);face.lineTo(w*.50f,h*.95f);face.lineTo(w*.28f,h*.70f);face.close();
    pt.setShader(new LinearGradient(0,h*.3f,w,h*.95f,PINK,ACC,Shader.TileMode.CLAMP));
    c.drawPath(face,pt);pt.setShader(null);
    Path muzzle=new Path();muzzle.moveTo(w*.33f,h*.63f);muzzle.lineTo(w*.67f,h*.63f);
    muzzle.lineTo(w*.50f,h*.92f);muzzle.close();pt.setColor(LAVENDER);c.drawPath(muzzle,pt);
    pt.setColor(0xFF120A24);
    c.drawCircle(w*.36f,h*.50f,Math.max(2,dp(2)),pt);
    c.drawCircle(w*.64f,h*.50f,Math.max(2,dp(2)),pt);
    Path nose=new Path();nose.moveTo(w*.44f,h*.72f);nose.lineTo(w*.56f,h*.72f);
    nose.lineTo(w*.50f,h*.81f);nose.close();c.drawPath(nose,pt);
    pt.setColor(TEXT);
    Path gem=new Path();gem.moveTo(cx,h*.36f);gem.lineTo(w*.56f,h*.46f);
    gem.lineTo(cx,h*.56f);gem.lineTo(w*.44f,h*.46f);gem.close();c.drawPath(gem,pt);
    return;}
   pt.setShader(new RadialGradient(cx,cy,r,new int[]{0x66A78BFA,0x228B5CF6,0},new float[]{0f,.55f,1f},Shader.TileMode.CLAMP));c.drawCircle(cx,cy,r,pt);
   pt.setShader(new RadialGradient(cx-r*.25f,cy-r*.3f,r*.62f,new int[]{0xFFEDE9FE,0xFFA78BFA,0xFF6D28D9,0xFF2E1065},new float[]{0f,.35f,.72f,1f},Shader.TileMode.CLAMP));c.drawCircle(cx,cy,r*.62f,pt);
   pt.setShader(null);pt.setStyle(Paint.Style.STROKE);pt.setStrokeWidth(Math.max(1,dp(1)));pt.setColor(0x66FFFFFF);c.drawCircle(cx,cy,r*.62f,pt);
   pt.setStyle(Paint.Style.FILL);pt.setColor(PINK);c.drawCircle(cx+r*.45f,cy-r*.45f,Math.max(2,dp(2)),pt);}};
  v.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));return v;}
 TextView eyebrow(String txt){TextView t=tv(txt.toUpperCase(Locale.ROOT),11,ACC,true);t.setLetterSpacing(0.14f);t.setPadding(0,dp(2),0,dp(6));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMargins(0,0,0,dp(8));t.setLayoutParams(lp);return t;}
 TextView tv(String s,int sp,int col,boolean bold){TextView t=new TextView(this);
  t.setText(LOWER&&bold&&s.length()<48?s.toLowerCase(Locale.ROOT):s);
  float fs=p.getString("font_scale","Normal").equals("Large")?1.15f:p.getString("font_scale","Normal").equals("Small")?0.9f:1f;t.setTextSize(sp*fs);t.setTextColor(col);
  if(FONT==1)t.setTypeface(Typeface.MONOSPACE,bold?Typeface.BOLD:Typeface.NORMAL);
  else if(FONT==0&&!SLEEK)t.setTypeface(Typeface.SERIF,bold?Typeface.BOLD:Typeface.NORMAL);
  else t.setTypeface(poppins(bold));
  t.setLetterSpacing(bold?-0.01f:0f);t.setLineSpacing(0,1.32f);
  t.setSingleLine(false);t.setEllipsize(null);return t;}
 Button btn(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(primary?0xFFFFFFFF:TEXT);b.setTypeface(poppins(true));
  b.setTextSize(14);b.setSingleLine(false);b.setEllipsize(null);b.setMinHeight(dp(52));b.setElevation(0);b.setMinimumWidth(0);b.setMinWidth(0);b.setBackground(pillState(primary));b.setTextColor(btnTextState(primary));b.setPadding(dp(16),dp(13),dp(16),dp(13));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(6),0,dp(6));b.setLayoutParams(lp);return b;}
 Button smallBtn(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(12);b.setTypeface(poppins(true));
  b.setTextColor(primary?0xFFFFFFFF:TEXT);b.setSingleLine(false);b.setEllipsize(null);b.setElevation(0);b.setBackground(pillState(primary));b.setTextColor(btnTextState(primary));b.setPadding(dp(14),dp(9),dp(14),dp(9));b.setMinimumWidth(0);b.setMinWidth(0);b.setMinHeight(dp(42));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));b.setLayoutParams(lp);return b;}
 // Category tile: icon chip + name + plain desc + count. Selected =
 // pink-violet gradient; unselected = glass with accent edge. Used for
 // Settings, Apps, History and Home categories so every category in the
 // app looks and behaves the same (Jan 2 polish).
 LinearLayout categoryTile(String icon,String title,String desc,String count,boolean selected){
  LinearLayout t=new LinearLayout(this);t.setOrientation(LinearLayout.VERTICAL);
  t.setPadding(dp(14),dp(13),dp(14),dp(13));t.setMinimumHeight(dp(104));
  if(selected){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
    SLEEK?new int[]{PINK,ACC}:new int[]{0xFF4C1D95,0xFF6D28D9});
   g.setCornerRadius(dp(SLEEK?22:16));t.setBackground(g);}
  else t.setBackground(glassBg(22));
  LinearLayout top=new LinearLayout(this);top.setOrientation(LinearLayout.HORIZONTAL);
  top.setGravity(Gravity.CENTER_VERTICAL);
  TextView ic=tv(icon,16,selected?0xFFFFFFFF:ACC,true);ic.setGravity(Gravity.CENTER);
  ic.setBackground(glassBg(999));ic.setPadding(dp(8),dp(5),dp(8),dp(5));
  top.addView(ic);
  TextView ct=tv(count,11,selected?0xFFFFFFFF:PINK,true);ct.setGravity(Gravity.END);
  top.addView(ct,new LinearLayout.LayoutParams(0,-2,1));t.addView(top);
  TextView ti=tv(title,14,TEXT,true);ti.setPadding(0,dp(9),0,0);
  ti.setMaxLines(1);ti.setEllipsize(android.text.TextUtils.TruncateAt.END);t.addView(ti);
  TextView de=tv(desc,11,selected?0xF2FFFFFF:MUT,false);de.setPadding(0,dp(2),0,0);
  de.setMaxLines(2);de.setEllipsize(android.text.TextUtils.TruncateAt.END);t.addView(de);
  return t;}
 // Two-column category grid. tiles.length may be odd; last row pads.
 void categoryGrid(LinearLayout parent,LinearLayout[] tiles){
  for(int i=0;i<tiles.length;i+=2){
   LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
   for(int k=i;k<Math.min(i+2,tiles.length);k++){
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
    lp.setMargins(k==i?0:dp(5),0,k==i?dp(5):0,dp(10));
    tiles[k].setLayoutParams(lp);row.addView(tiles[k]);}
   if(i+1>=tiles.length){View sp=new View(this);
    sp.setLayoutParams(new LinearLayout.LayoutParams(0,1,1));row.addView(sp);}
   parent.addView(row);}}
 LinearLayout card(String title){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
  c.setBackground(cardBg());c.setPadding(dp(pad()),dp(pad()),dp(pad()),dp(pad()));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(16));c.setLayoutParams(lp);
  c.setElevation(0);
  if(title!=null){TextView h=tv(title,16,TEXT,true);h.setPadding(0,0,0,dp(14));c.addView(h);}content.addView(c);return c;}
 String fmtSize(long n){if(n>=1073741824L)return String.format(Locale.US,"%.1f GB",n/1073741824.0);
  if(n>=1048576)return String.format(Locale.US,"%.1f MB",n/1048576.0);
  if(n>=1024)return String.format(Locale.US,"%.0f KB",n/1024.0);return n+" B";}
 void setStatus(String s){if(status!=null)status.setText(s);p.edit().putString("last_result",s).apply();}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void copyText(String label,String s){ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
  cm.setPrimaryClip(ClipData.newPlainText(label,s));toast("Copied "+label);}

 // Single centered dialog (Universal Installer style): every popup —
 // install, ROM, menus, confirms — is one centered card with dim
 // behind, never a bottom sheet and never stacked duplicates.
 void centerDialog(Dialog d,float widthFrac,float heightFrac){
  Window w=d.getWindow();if(w==null)return;
  w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
  w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(0.62f);
  WindowManager.LayoutParams lp=w.getAttributes();
  lp.width=(int)(getResources().getDisplayMetrics().widthPixels*widthFrac);
  lp.height=heightFrac>0?(int)(getResources().getDisplayMetrics().heightPixels*heightFrac)
   :WindowManager.LayoutParams.WRAP_CONTENT;
  lp.x=0;lp.y=0;lp.gravity=Gravity.CENTER;w.setAttributes(lp);}
 GradientDrawable dialogBg(int stroke){
  GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   new int[]{CARD,CARD2});
  bg.setCornerRadius(dp(Math.max(corner(),24)));
  bg.setStroke(Math.max(1,dp(2)),stroke);return bg;}
 void haptic(View v){if(p.getBoolean("haptics",true))try{v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);}catch(Exception e){}}
 void build(){
  FrameLayout frame=new FrameLayout(this);frame.setBackground(pageBg());frame.addView(auraView());
  ScrollView sv=new ScrollView(this);mainScroll=sv;
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
  root.setPadding(dp(20),dp(28),dp(20),dp(132));sv.addView(root);frame.addView(sv);
  String[] titles={"Sleek Installer","Queue","Apps","Settings","History"};
  String[] subs={"Android packages, split packages, and bundles","Batch installs, split packages, and safety checks","Inspect, extract, and manage installed apps","Authorizer, install options, appearance, and safety","Recent installs and extractions"};
  LinearLayout hero=new LinearLayout(this);hero.setOrientation(LinearLayout.HORIZONTAL);
  hero.setGravity(Gravity.CENTER_VERTICAL);hero.setPadding(0,dp(4),0,dp(20));
  hero.addView(orbView(SLEEK?52:44));
  LinearLayout ht2=new LinearLayout(this);ht2.setOrientation(LinearLayout.VERTICAL);ht2.setPadding(dp(16),0,0,0);
  TextView title=tv(titles[tab],26,TEXT,true);title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);ht2.addView(title);
  TextView sub=tv(subs[tab],13,MUT,false);sub.setPadding(0,dp(4),0,0);sub.setMaxLines(2);sub.setEllipsize(android.text.TextUtils.TruncateAt.END);ht2.addView(sub);
  hero.addView(ht2,new LinearLayout.LayoutParams(0,-2,1));
  TextView verChip=tv(VER,11,SLEEK?PINK:ACC,true);verChip.setBackground(glassBg(999));verChip.setPadding(dp(10),dp(5),dp(10),dp(5));
  hero.addView(verChip);root.addView(hero);
  status=tv(p.getString("last_result","Ready. Pick a package or open one from your file manager."),13,MUT,false);
  status.setBackground(glassBg(14));status.setPadding(dp(18),dp(15),dp(18),dp(15));status.setLineSpacing(0,1.35f);
  LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,-2);slp.setMargins(0,0,0,dp(16));
  status.setLayoutParams(slp);if(tab==0||tab==1)root.addView(status);
  status.setOnLongClickListener(v->{haptic(v);copyText("status",status.getText().toString());return true;});
  content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);root.addView(content);
  if(tab==0)homeTab();else if(tab==1)queueTab();else if(tab==2)appsTab();else if(tab==3)settingsTab();else historyTab();
  // floating bottom bar (InstallerX-style)
  LinearLayout bar=new LinearLayout(this);bar.setOrientation(LinearLayout.HORIZONTAL);
  bar.setGravity(Gravity.CENTER_VERTICAL);
  boolean floating=p.getBoolean("floating_bar",true);
  GradientDrawable barBg=new GradientDrawable();
  barBg.setColor(SLEEK?0xF2120A24:CARD);barBg.setCornerRadius(dp(floating?(SLEEK?28:20):0));
  barBg.setStroke(Math.max(1,dp(1)),SLEEK?0x40E8B7FF:LINE);
  bar.setBackground(barBg);
  bar.setPadding(dp(6),dp(6),dp(6),dp(6));bar.setElevation(dp(8));
  String[] names={"Home","Queue","Apps","Settings","History"};
  String[] icons={"⌂","▦","▣","⚙","↺"};
  boolean labels=p.getBoolean("bar_labels",true);
  for(int i=0;i<names.length;i++){final int idx=i;
   LinearLayout item=new LinearLayout(this);item.setOrientation(LinearLayout.VERTICAL);
   item.setGravity(Gravity.CENTER);item.setPadding(dp(4),dp(8),dp(4),dp(8));item.setMinimumHeight(dp(62));
   if(tab==i){GradientDrawable sel=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
     SLEEK?new int[]{PINK,ACC}:new int[]{0xFF4C1D95,0xFF6D28D9});
    sel.setCornerRadius(dp(SLEEK?999:14));item.setBackground(sel);}
   TextView ic=tv(icons[i],18,TEXT,true);ic.setGravity(Gravity.CENTER);item.addView(ic);
   if(labels){TextView lb=tv(names[i],10,tab==i?TEXT:MUT,tab==i);lb.setGravity(Gravity.CENTER);item.addView(lb);}
   {TextView badge=tv(i==1&&!queue.isEmpty()?queue.size()+"":" ",9,tab==i?0xFFFFFFFF:PINK,true);badge.setGravity(Gravity.CENTER);item.addView(badge);}
   item.setOnClickListener(v->{haptic(v);tab=idx;build();});
   item.setOnLongClickListener(v->{haptic(v);showCustomizeMenu();return true;});
   bar.addView(item,new LinearLayout.LayoutParams(0,-2,1));}
  FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
  if(floating)blp.setMargins(dp(16),0,dp(16),dp(16));
  frame.addView(bar,blp);
  applyPoppins(frame);
  setContentView(frame);
 }
 void buildKeepScroll(){final int y=mainScroll==null?0:mainScroll.getScrollY();
  build();if(mainScroll!=null)mainScroll.post(()->mainScroll.scrollTo(0,y));}
 void showMenu(String title,String[] items,java.util.function.IntConsumer onPick){
  Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
  LinearLayout sheet=new LinearLayout(this);sheet.setOrientation(LinearLayout.VERTICAL);
  sheet.setBackground(dialogBg(LINE));sheet.setPadding(dp(24),dp(20),dp(24),dp(20));
  sheet.addView(tv(title,17,TEXT,true));
  ScrollView menuSv=new ScrollView(this);
  LinearLayout menuRows=new LinearLayout(this);menuRows.setOrientation(LinearLayout.VERTICAL);
  menuSv.addView(menuRows);
  for(int i=0;i<items.length;i++){final int idx=i;
   TextView row=tv(items[i],15,TEXT,false);row.setPadding(dp(4),dp(15),dp(4),dp(15));
   row.setMinimumHeight(dp(52));
   row.setOnClickListener(v->{d.dismiss();onPick.accept(idx);});menuRows.addView(row);}
  sheet.addView(menuSv,new LinearLayout.LayoutParams(-1,
   Math.min((int)(getResources().getDisplayMetrics().heightPixels*0.68),dp(56)*Math.max(1,items.length))));
  applyPoppins(sheet);d.setContentView(sheet);centerDialog(d,0.92f,0);
  d.show();}
 void showCustomizeMenu(){
  showMenu("Customize Sleek",new String[]{
   "UI style: "+p.getString("ui_style","Material"),
   "Theme: "+p.getString("theme","Sleek"),
   "Accent: "+p.getString("accent","Preset"),
   (p.getBoolean("bar_labels",true)?"Hide":"Show")+" bottom-bar labels",
   (p.getBoolean("floating_bar",true)?"Dock":"Float")+" bottom bar",
   "Open Look settings"},idx->{
   if(idx==0)cyclePref("ui_style",new String[]{"Material","Miuix-like","Phantom Glass"});
   else if(idx==1){cyclePref("theme",THEMES);p.edit().putString("accent","Preset").apply();}
   else if(idx==2)cyclePref("accent",new String[]{"Preset","Violet","Pink","Blue","Green","Orange","White"});
   else if(idx==3)p.edit().putBoolean("bar_labels",!p.getBoolean("bar_labels",true)).apply();
   else if(idx==4)p.edit().putBoolean("floating_bar",!p.getBoolean("floating_bar",true)).apply();
   else{tab=3;subTab=2;}
   applyTheme();build();});}
 void cyclePref(String key,String[] opts){String cur=p.getString(key,opts[0]);int n=0;
  for(int i=0;i<opts.length;i++)if(opts[i].equals(cur))n=(i+1)%opts.length;
  p.edit().putString(key,opts[n]).apply();setStatus(key+": "+opts[n]);}
 // ---------- Home ----------
 boolean shizukuInstalled(){try{getPackageManager().getPackageInfo("moe.shizuku.privileged.api",0);return true;}catch(Exception e){return false;}}
 void homeTab(){
  LinearLayout c=card(null);
  boolean can=getPackageManager().canRequestPackageInstalls();
  LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.HORIZONTAL);head.setGravity(Gravity.CENTER_VERTICAL);
  head.addView(tv("✦",22,ACC,true));
  LinearLayout ht=new LinearLayout(this);ht.setOrientation(LinearLayout.VERTICAL);ht.setPadding(dp(12),0,0,0);
  ht.addView(tv(can?"Ready to install":"Install permission needed",19,TEXT,true));
  String storageLine="";
  try{android.os.StatFs fs=new android.os.StatFs(Environment.getDataDirectory().getPath());
   storageLine="  •  "+fmtSize(fs.getAvailableBytes())+" free";}catch(Exception ignored){}
  ht.addView(tv(p.getString("mode","Session (system)")+storageLine,13,MUT,false));
  head.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  head.addView(tv("●",14,can?OK:WARN,true));c.addView(head);
  LinearLayout stats=new LinearLayout(this);stats.setOrientation(LinearLayout.HORIZONTAL);
  stats.setPadding(0,dp(16),0,dp(2));
  String hist=p.getString("history","");int histN=hist.trim().isEmpty()?0:hist.trim().split("\n").length;
  String[][] st={{"Queued",queue.size()+""},{"History",histN+""},
   {"Permission",can?"Allowed":"Needed"}};
  for(int i=0;i<st.length;i++){LinearLayout cell=new LinearLayout(this);
   cell.setOrientation(LinearLayout.VERTICAL);cell.setBackground(glassBg(20));
   cell.setPadding(dp(14),dp(12),dp(14),dp(12));cell.setMinimumHeight(dp(64));
   cell.addView(tv(st[i][0],10,MUT,true));
   TextView vv=tv(st[i][1],15,i==2&&!can?WARN:TEXT,true);vv.setPadding(0,dp(2),0,0);cell.addView(vv);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
   lp.setMargins(i==0?0:dp(6),0,i==2?0:dp(6),0);cell.setLayoutParams(lp);stats.addView(cell);}
  c.addView(stats);
  if(!can){Button u=btn("Allow install unknown apps (this app)",true);
   u.setOnClickListener(v->{try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(Exception e){setStatus(e.getMessage());}});c.addView(u);}
  String defH=defaultHandlerPkg();
  if(!getPackageName().equals(defH)){LinearLayout dc=card("Sleek isn't the default installer yet");
   dc.addView(tv("APKs open in "+(defH==null?"a chooser":defH)+" right now. Tap below: Sleek clears that default (root: handler screen only, session confirms keep working) or walks you through Always.",13,MUT,false));
   Button tb=btn("Make Sleek the default installer",true);
   tb.setOnClickListener(v->takeoverFlow());dc.addView(tb);}
  LinearLayout pk=card("Install a package");
  pk.addView(tv("Pick a category — Sleek sniffs the file content, so renamed bundles still open.",12,MUT,false));
  LinearLayout[] homeCats={
   categoryTile("▣","Packages","APK · APKS · APKM · XAPK","›",true),
   categoryTile("↓","Downloads","Find packages already downloaded","›",false),
   categoryTile("▤","All files","Any file, any name or extension","›",false),
   categoryTile("▦","Queue",queue.isEmpty()?"Batch installs, in order":"Batch installs waiting",queue.size()+"",false)};
  homeCats[0].setOnClickListener(v->{haptic(v);pickFiles(true);});
  homeCats[1].setOnClickListener(v->{haptic(v);findPackages();});
  homeCats[2].setOnClickListener(v->{haptic(v);pickFiles(false);});
  homeCats[3].setOnClickListener(v->{haptic(v);tab=1;build();});
  categoryGrid(pk,homeCats);
  if(!queue.isEmpty()){Button b3=btn("Open queue ("+queue.size()+")",false);
   b3.setOnClickListener(v->{tab=1;build();});pk.addView(b3);}
  pk.addView(tv("Patched apps install as-is — Sleek never modifies or re-signs your file; if the original is installed, Sleek will tell you to uninstall it first. Or open a package from any file manager and choose Sleek Installer → Always.",12,MUT,false));
  if(!queue.isEmpty()){LinearLayout qc=card("Up next in queue");
   for(int i=0;i<Math.min(3,queue.size());i++){Job q=queue.get(i);refreshInstalled(q);
    TextView ql=tv((i+1)+".  "+q.label+"  "+q.version+"  •  "+verb(q),13,TEXT,false);
    ql.setPadding(0,dp(3),0,dp(3));qc.addView(ql);}
   if(queue.size()>3)qc.addView(tv("+"+(queue.size()-3)+" more…",12,MUT,false));
   Button oq=btn("Open queue ("+queue.size()+")",true);
   oq.setOnClickListener(v->{tab=1;build();});qc.addView(oq);}
  LinearLayout romCard=card("Update system — ROM zip");
  romCard.addView(tv("Open a Resurrection Remix (or other) ROM .zip and update this phone directly from it. Sleek checks the device, build date and zip type first — a wrong-device zip is blocked. Current build: "
   +Build.DISPLAY+" • Android "+Build.VERSION.RELEASE+" • "+Build.DEVICE
   +(slotSuffix().isEmpty()?"":" • slot "+slotSuffix()),13,MUT,false));
  Button romBtn=btn("Browse ROM zip — Resurrection Remix update",true);
  romBtn.setOnClickListener(v->pickRomZip());romCard.addView(romBtn);
  romCard.addView(tv("A/B payload zips update the inactive slot in the background (root, update_engine) and only reboot when you say so. Recovery zips are staged for recovery. ROM zips never join the APK queue.",12,MUT,false));
  LinearLayout r=card("Recent");
  String h=p.getString("history","");
  if(h.isEmpty())r.addView(tv("Nothing yet. Installs and failures land here.",13,MUT,false));
  else{String[] lines=h.split("\n");for(int i=0;i<Math.min(4,lines.length);i++){TextView hl=tv(historyLine(lines[i]),13,TEXT,false);hl.setPadding(0,dp(4),0,dp(4));hl.setLineSpacing(0,1.25f);r.addView(hl);}}
 }
 String historyLine(String line){String[] parts=line.split("\\|",2);String when="";
  try{when=new java.text.SimpleDateFormat("MMM d, h:mm a",Locale.US).format(new Date(Long.parseLong(parts[0])));}catch(Exception e){}
  return when+"  "+(parts.length>1?parts[1]:line);}

 // ---------- Queue ----------
 void queueTab(){
  reconcileQueue(); // installed items never linger here
  LinearLayout c=card(null);
  LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.HORIZONTAL);
  head.setGravity(Gravity.CENTER_VERTICAL);
  LinearLayout ht=new LinearLayout(this);ht.setOrientation(LinearLayout.VERTICAL);
  ht.addView(tv(queue.isEmpty()?"Queue is clear":"Queue  •  "+queue.size(),19,TEXT,true));
  String subLine;
  if(queue.isEmpty())subLine="Pick packages to batch-install them in order. Installed packages leave automatically.";
  else{int[] kc=new int[4];for(Job j:queue){refreshInstalled(j);kc[kind(j)]++;}
   String[] kn={"new","updates","reinstalls","downgrades"};List<String> ks=new ArrayList<>();
   for(int i=0;i<4;i++)if(kc[i]>0)ks.add(kc[i]+" "+kn[i]);
   subLine=String.join("  •  ",ks)+"  •  runs top to bottom";}
  TextView subT=tv(subLine,13,MUT,false);subT.setPadding(0,dp(3),0,0);ht.addView(subT);
  head.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  head.addView(tv(queue.isEmpty()?"✓":"▦",20,queue.isEmpty()?OK:ACC,true));c.addView(head);
  if(!queue.isEmpty()){Button all=btn(batchRunning?"Installing queue…":"Install all ("+queue.size()+")",true);
   all.setEnabled(!batchRunning);all.setOnClickListener(v->batchInstall());c.addView(all);}
  LinearLayout qr=new LinearLayout(this);qr.setOrientation(LinearLayout.HORIZONTAL);
  Button pick=smallBtn("Pick packages",queue.isEmpty());pick.setOnClickListener(v->pickFiles());qr.addView(pick);
  if(!queue.isEmpty()){
   Button dedupe=smallBtn("Duplicates",false);
   dedupe.setOnClickListener(v->{Set<String> seen2=new HashSet<>();int removed=0;
    for(Job q:new ArrayList<>(queue))if(!seen2.add(q.pkg+"|"+q.versionCode)){
     queue.remove(q);deleteJobCache(q);removed++;}
    saveQueueUris();build();setStatus(removed>0?"Removed "+removed+" duplicates.":"No duplicates in queue.");});
   qr.addView(dedupe);
   Button clear=smallBtn("Clear",false);
   Runnable doClear=()->{for(Job q:new ArrayList<>(queue))deleteJobCache(q);
    queue.clear();saveQueueUris();build();setStatus("Queue cleared.");};
   clear.setOnClickListener(v->{if(p.getBoolean("queue_confirm_clear",true))
     new AlertDialog.Builder(this).setTitle("Clear queue?")
      .setMessage("Remove all "+queue.size()+" queued packages? Files on disk are not deleted.")
      .setPositiveButton("Clear",(d2,w2)->doClear.run())
      .setNegativeButton("Cancel",null).show();
    else doClear.run();});
   qr.addView(clear);}
  c.addView(qr);
  Set<String> seen=new HashSet<>();
  for(Job j:new ArrayList<>(queue)){
   boolean dup=!seen.add(j.pkg);
   LinearLayout jc=card(null);
   LinearLayout jh=new LinearLayout(this);jh.setOrientation(LinearLayout.HORIZONTAL);
   jh.setGravity(Gravity.CENTER_VERTICAL);
   ImageView iv=new ImageView(this);
   if(j.icon!=null)iv.setImageDrawable(j.icon);else iv.setImageResource(android.R.drawable.sym_def_app_icon);
   iv.setBackground(glassBg(16));iv.setPadding(dp(6),dp(6),dp(6),dp(6));
   jh.addView(iv,new LinearLayout.LayoutParams(dp(52),dp(52)));
   LinearLayout jt=new LinearLayout(this);jt.setOrientation(LinearLayout.VERTICAL);
   jt.setPadding(dp(12),0,0,0);
   jt.addView(tv(j.label+"  "+j.version+(dup?"  ⚠ duplicate":""),16,TEXT,true));
   jt.addView(tv(j.pkg+"  •  "+fmtSize(j.totalSize)
    +(j.parts.size()>1?"  •  "+j.parts.size()+" parts":""),12,MUT,false));
   jh.addView(jt,new LinearLayout.LayoutParams(0,-2,1));
   Button menuB=new Button(this);menuB.setText("⋮");menuB.setTextSize(19);menuB.setTextColor(TEXT);
   menuB.setBackground(glassBg(999));menuB.setMinimumWidth(0);menuB.setMinWidth(0);menuB.setPadding(0,0,0,0);
   menuB.setOnClickListener(v->showMenu(j.label,new String[]{
    "Move up","Move down","Details","Copy package name","Copy SHA-256",
    "Save per-app profile","Add to blacklist","Remove from queue"},idx->{
    int i=queue.indexOf(j);
    if(idx==0&&i>0){queue.remove(i);queue.add(i-1,j);saveQueueUris();build();}
    else if(idx==1&&i>=0&&i<queue.size()-1){queue.remove(i);queue.add(i+1,j);saveQueueUris();build();}
    else if(idx==2)showDetails(j);
    else if(idx==3)copyText("package",j.pkg);else if(idx==4)copyText("SHA-256",j.sha);
    else if(idx==5){p.edit().putString("profile_pkg_"+j.pkg,serializeOptions()).apply();toast("Per-app profile saved");}
    else if(idx==6){String bl=p.getString("blacklist","");
     if(!bl.contains(j.pkg))p.edit().putString("blacklist",bl.isEmpty()?j.pkg:bl+","+j.pkg).apply();
     setStatus("Blacklisted "+j.pkg);}
    else if(idx==7){queue.remove(j);saveQueueUris();deleteJobCache(j);build();}}));
   jh.addView(menuB,new LinearLayout.LayoutParams(dp(44),dp(44)));
   jc.addView(jh);
   int qk=kind(j);
   TextView kindT=tv((qk==3?"⚠ ":"✦ ")+kindLine(j),13,qk==3?WARN:qk==1?OK:ACC,true);
   kindT.setPadding(0,dp(10),0,0);jc.addView(kindT);
   if(j.sigMatch==0)jc.addView(tv("⚠ Different signature — uninstall the old copy first (normal for patched apps)",13,PINK,true));
   if(j.risk>20)jc.addView(tv("Offline risk "+j.risk+"/100 — "+j.riskNotes,12,j.risk>50?PINK:WARN,true));
   if(!j.lastResult.isEmpty())jc.addView(tv(j.lastResult,13,
    j.lastOk==1?OK:j.lastOk==0?PINK:MUT,true));
   // Parts stay tucked away unless this is a split bundle.
   if(j.parts.size()>1){
    LinearLayout partsBox=new LinearLayout(this);partsBox.setOrientation(LinearLayout.VERTICAL);
    partsBox.setVisibility(View.GONE);
    Part baseP=basePart(j);
    for(Part part:j.parts){CheckBox cb=new CheckBox(this);
     boolean isBase=part==baseP;if(isBase)part.selected=true;
     cb.setText((part.obb?"OBB  ":"APK  ")+part.name+"  ("+fmtSize(part.size)+")"+(isBase?"  •  base, required":""));
     cb.setTextColor(TEXT);cb.setTextSize(13);
     cb.setButtonTintList(android.content.res.ColorStateList.valueOf(ACC));
     cb.setChecked(part.selected);cb.setEnabled(!isBase);
     cb.setOnCheckedChangeListener((v,chk)->part.selected=chk);partsBox.addView(cb);}
    Button partsBtn=smallBtn("Parts ("+j.parts.size()+")  ›",false);
    partsBtn.setOnClickListener(v->{boolean show=partsBox.getVisibility()!=View.VISIBLE;
     partsBox.setVisibility(show?View.VISIBLE:View.GONE);
     partsBtn.setText("Parts ("+j.parts.size()+")  "+(show?"⌄":"›"));});
    LinearLayout pr=new LinearLayout(this);pr.setOrientation(LinearLayout.HORIZONTAL);
    pr.addView(partsBtn);jc.addView(pr);jc.addView(partsBox);}
   LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
   row.setPadding(0,dp(8),0,0);
   Button rem=smallBtn("Remove",false);
   rem.setOnClickListener(v->{queue.remove(j);saveQueueUris();deleteJobCache(j);build();});
   row.addView(rem);
   Button ins=smallBtn(j.lastOk==0?"Retry — "+verb(j).toLowerCase(Locale.ROOT)
    :p.getBoolean("confirm_install",true)?"Review & "+verb(j).toLowerCase(Locale.ROOT):verb(j),true);
   ins.setLayoutParams(new LinearLayout.LayoutParams(0,-2,2));
   ins.setOnClickListener(v->requestInstall(j,false));row.addView(ins);
   jc.addView(row);
  }
 }
 void pickRomZip(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
  i.addCategory(Intent.CATEGORY_OPENABLE);
  i.setType("application/zip");
  i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/zip",
   "application/x-zip-compressed","application/octet-stream"});
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  setStatus("Pick the Resurrection Remix ROM .zip — Sleek checks device/build before anything flashes.");
  try{startActivityForResult(i,7);}catch(Exception e){
   setStatus("No zip picker: "+e.getMessage()+" — use Browse all files instead.");}}
 void pickFiles(){pickFiles(false);}
 void pickFiles(boolean packagesOnly){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);
  // No MIME restriction: .apks/.apkm/.xapk often have no registered type and
  // pickers grey them out. Sleek sniffs file content instead of trusting names.
  i.setType("*/*");
  i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  try{startActivityForResult(i,7);}catch(Exception e){setStatus("No file picker: "+e.getMessage());}}
 protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);
  if(req==21){biometricOk=(res==RESULT_OK);
   setStatus(biometricOk?"Device authentication OK — tap Install again.":"Device authentication cancelled.");
   return;}
  if(res!=RESULT_OK||data==null)return;
  if(req==7){LinkedHashSet<Uri> uris=new LinkedHashSet<>();
   if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++){Uri u=data.getClipData().getItemAt(i).getUri();if(u!=null)uris.add(u);}
   if(data.getData()!=null)uris.add(data.getData());
   for(Uri u:uris)addUri(u,true);}
  else if(req==13&&data.getData()!=null&&pendingObbJob!=null)attachObb(pendingObbJob,data.getData());
  else if(req==11&&data.getData()!=null)exportBackup(data.getData());
  else if(req==12&&data.getData()!=null)importBackup(data.getData());}
 void handleIntent(Intent i){if(i==null)return;
  String act=i.getAction();if(act==null||act.equals(Intent.ACTION_MAIN))return;
  // File managers put the SAME uri in data, EXTRA_STREAM and ClipData.
  // Collect into a set or every file opens 2-3 times.
  LinkedHashSet<String> seen=new LinkedHashSet<>();List<Uri> uris=new ArrayList<>();
  java.util.function.Consumer<Uri> add=u->{if(u!=null&&seen.add(u.toString()))uris.add(u);};
  add.accept(i.getData());
  if(i.hasExtra(Intent.EXTRA_STREAM)){Object o=i.getParcelableExtra(Intent.EXTRA_STREAM);
   if(o instanceof Uri)add.accept((Uri)o);
   else if(o instanceof ArrayList)for(Object x:(ArrayList)o)if(x instanceof Uri)add.accept((Uri)x);}
  if(i.getClipData()!=null)for(int k=0;k<i.getClipData().getItemCount();k++)add.accept(i.getClipData().getItemAt(k).getUri());
  if(uris.isEmpty())return;
  String sig=act+"|"+seen;long now=System.currentTimeMillis();
  if(sig.equals(lastIntentSig)&&now-lastIntentAt<3000){setStatus("duplicate open ignored");return;}
  lastIntentSig=sig;lastIntentAt=now;
  int gf=i.getFlags();
  for(Uri u:uris){
   if((gf&Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)!=0)
    try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}
   addUri(u,true,true);}}
 String displayName(Uri u){String n=null;
  try(Cursor c=getContentResolver().query(u,null,null,null,null)){
   if(c!=null&&c.moveToFirst()){int idx=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(idx>=0)n=c.getString(idx);}}catch(Exception e){}
  if(n==null||n.isEmpty()){n=u.getLastPathSegment();if(n==null)n="package";}
  return n;}
 void addUri(Uri uri,boolean showPopup){addUri(uri,showPopup,false);}
 void addUri(Uri uri,boolean showPopup,boolean forceSheet){addUri(uri,showPopup,forceSheet,false);}
 void addUri(Uri uri,boolean showPopup,boolean forceSheet,boolean quietRestore){
  if(uri==null)return;String key=uri.toString();
  Job existing=queueFind(uri,null);
  // A file re-opened from a file manager may have been replaced at the same
  // URI (re-downloaded patched build) — re-analyze instead of showing the
  // stale job/parts. Same-content is caught by SHA below.
  if(existing!=null&&!forceSheet){if(!quietRestore)setStatus("already queued: "+existing.label);
   if(showPopup)showInstallPopup(existing);return;}
  synchronized(analyzing){
   if(!analyzing.add(key)){
    // Already being analyzed (e.g. queue restore at launch). Remember that
    // this open wants the sheet, or the tap/open silently does nothing.
    if(showPopup||forceSheet)analyzingWantSheet.put(key,true);
    if(!quietRestore)setStatus("opening "+displayName(uri)+"…");return;}
   if(showPopup||forceSheet)analyzingWantSheet.put(key,true);}
  try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}
  if(!quietRestore){setStatus("analyzing "+displayName(uri)+"…");phase("analyzing "+displayName(uri)+"…");}
  new Thread(()->{try{Job j=analyze(uri);
    runOnUiThread(()->{boolean wantSheet;
     synchronized(analyzing){analyzing.remove(key);
      wantSheet=Boolean.TRUE.equals(analyzingWantSheet.remove(key));}
     if(j.rom!=null){ // ROM/update zip: own sheet, never queued
      setStatus("ROM zip: "+j.label+" — review the update sheet before anything is flashed.");
      showRomSheet(j);return;}
     Job dup=queueFind(uri,j.sha);
     if(dup!=null&&dup.sha.equals(j.sha)){deleteJobCache(j);
      if(!quietRestore)setStatus("already queued: "+dup.label);
      if(wantSheet||showPopup||forceSheet)showInstallPopup(dup);return;}
     if(dup!=null){queue.remove(dup);deleteJobCache(dup);} // replaced file, same URI
     j.restored=quietRestore;queue.add(j);reconcileQueue();saveQueueUris();
     String prof=p.getString("profile_pkg_"+j.pkg,"");
     if(p.getBoolean("per_app_profiles",true)&&!prof.isEmpty()){applyProfileString(prof);
      if(!quietRestore)setStatus("Per-app profile applied for "+j.pkg);}
     if(quietRestore&&!wantSheet){if(tab==1||tab==0)buildKeepScroll();return;}
     if(!forceSheet&&!wantSheet)tab=1;
     build();setStatus("Ready: "+j.label+" "+j.version+" ("+j.parts.size()+" parts, risk "+j.risk+"/100)");
     if(forceSheet){String pres=p.getString("presentation","Dialog");
      if(pres.startsWith("Ignore")){queue.remove(j);saveQueueUris();deleteJobCache(j);
       setStatus("Ignored install request (presentation=Ignore): "+j.label);
       recordHistory("Ignored request: "+j.label+" "+j.version);build();}
      else if(pres.startsWith("Background")){tab=1;build();
       setStatus("Queued in background: "+j.label+" — open Queue to install.");}
      else showInstallPopup(j,pres.startsWith("Dialog auto"));}
     else if(showPopup&&p.getBoolean("auto_install",false))requestInstall(j,true);
     else if(showPopup||wantSheet)showInstallPopup(j);});
   }catch(Exception e){synchronized(analyzing){analyzing.remove(key);analyzingWantSheet.remove(key);}
    runOnUiThread(()->{if(quietRestore)return;
     setStatus("analyze failed: "+e.getMessage());
     new AlertDialog.Builder(this).setTitle("Couldn't read that file")
      .setMessage(e.getMessage()+"\n\nPick it with the file picker (grants access), or allow all-files access so Downloads can be read directly.")
      .setPositiveButton("Pick file", (d,w)->pickFiles(true))
      .setNeutralButton("All-files access",(d,w)->requestAllFiles())
      .setNegativeButton("Cancel",null).show();});}}).start();}
 void deleteJobCache(Job j){try{
   java.util.Set<File> keep=new HashSet<>();
   for(Job q:queue)for(Part part:q.parts)if(part.file!=null)keep.add(part.file.getParentFile());
   if(j.sourceFile!=null){File dir=j.sourceFile.getParentFile();
    if(dir!=null&&!keep.contains(dir))deleteTree(dir);}
  }catch(Exception ignored){}}
 void deleteTree(File f){if(f==null||!f.exists())return;
  if(f.isDirectory()){File[] kids=f.listFiles();if(kids!=null)for(File k:kids)deleteTree(k);}
  f.delete();}
 void cleanupCache(){new Thread(()->{try{
   java.util.Set<String> keep=new HashSet<>();
   for(Job q:queue)for(Part part:q.parts)if(part.file!=null&&part.file.getParentFile()!=null)
    keep.add(part.file.getParentFile().getAbsolutePath());
   File[] kids=getCacheDir().listFiles();
   if(kids!=null)for(File k:kids)
    if((k.getName().startsWith("job")||k.getName().startsWith("obb"))
       &&!keep.contains(k.getAbsolutePath())
       &&System.currentTimeMillis()-k.lastModified()>3600000)deleteTree(k);
  }catch(Exception ignored){}}).start();}
 void saveQueueUris(){StringBuilder sb=new StringBuilder();Set<String> seen=new HashSet<>();
  for(Job j:queue)if(j.uri!=null&&seen.add(j.uri.toString()))sb.append(j.uri.toString()).append("\n");
  p.edit().putString("queue_uris",sb.toString()).commit();} // commit: process death must not resurrect installed items
 void restoreQueue(){if(restoredQueue)return;restoredQueue=true;
  if(!p.getBoolean("restore_queue",true))return;
  String s=p.getString("queue_uris","");if(s.isEmpty())return;
  for(String line:s.split("\n"))if(!line.trim().isEmpty())
   try{Uri u=Uri.parse(line.trim());
    if(queueFind(u,null)==null)addUri(u,false,false,true);}catch(Exception e){}}


 void requestAllFiles(){
  if(Build.VERSION.SDK_INT>=30){
   if(Environment.isExternalStorageManager()){setStatus("All-files access already granted — open the APK again.");return;}
   try{Intent i=new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
     Uri.parse("package:"+getPackageName()));startActivity(i);return;}catch(Exception e){}
   try{startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));return;}catch(Exception e){}
  }
  try{requestPermissions(new String[]{"android.permission.READ_EXTERNAL_STORAGE"},2);}catch(Exception e){}
  setStatus("Grant storage access, then open the APK again.");}
 // Copy uri -> src hashing as we go. Fallbacks for grant-less Downloads
 // URIs (content://media/external/downloads/NNN with no FLAG_GRANT):
 // 1) content stream 2) MediaStore DATA path direct 3) root cp of the
 // resolved path, else newest matching name in /sdcard/Download.
 void copySource(Uri uri,File src,MessageDigest md,byte[] buf)throws Exception{
  Exception first=null;
  try(InputStream in=getContentResolver().openInputStream(uri)){
   if(in==null)throw new Exception("Cannot open file");
   try(OutputStream out=new FileOutputStream(src)){
    int n;while((n=in.read(buf))>0){out.write(buf,0,n);md.update(buf,0,n);}}
   if(src.length()>0)return;
  }catch(Exception e){first=e;}
  // Resolve a real path: file://, MediaStore DATA, or display name.
  String path=null,name=displayName(uri);
  if("file".equals(uri.getScheme()))path=uri.getPath();
  if(path==null)try(Cursor c=getContentResolver().query(uri,
    new String[]{MediaStore.MediaColumns.DATA,MediaStore.MediaColumns.DISPLAY_NAME},null,null,null)){
   if(c!=null&&c.moveToFirst()){
    int di=c.getColumnIndex(MediaStore.MediaColumns.DATA);
    if(di>=0)path=c.getString(di);
    int ni=c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
    if(ni>=0&&c.getString(ni)!=null)name=c.getString(ni);}}catch(Exception e){}
  if(path!=null){
   File pf=new File(path);
   if(pf.canRead()){hashCopy(pf,src,md,buf);if(src.length()>0)return;}
  }
  // Root copy (Cali runs Root authorizer): resolved path first,
  // then exact name in Download dirs, newest first.
  StringBuilder cmd=new StringBuilder();
  if(path!=null)cmd.append("cp ").append(shellQuote(path)).append(" ")
    .append(shellQuote(src.getAbsolutePath())).append(" 2>/dev/null; ");
  cmd.append("if [ ! -s ").append(shellQuote(src.getAbsolutePath())).append(" ]; then ")
     .append("for d in /sdcard/Download /storage/emulated/0/Download; do ")
     .append("f=$(ls -t \"$d\"/").append(shellQuote(name)).append(" 2>/dev/null | head -1); ")
     .append("[ -n \"$f\" ] && cp \"$f\" ").append(shellQuote(src.getAbsolutePath()))
     .append(" && break; done; fi; chmod 644 ").append(shellQuote(src.getAbsolutePath()))
     .append("; wc -c < ").append(shellQuote(src.getAbsolutePath()));
  try{runSu(cmd.toString());}catch(Exception e){}
  if(src.length()>0){
   long expected=-1;
   try(Cursor c=getContentResolver().query(uri,
     new String[]{MediaStore.MediaColumns.SIZE},null,null,null)){
    if(c!=null&&c.moveToFirst()){int si=c.getColumnIndex(MediaStore.MediaColumns.SIZE);
     if(si>=0)expected=c.getLong(si);}}catch(Exception ignored){}
   if(expected>0&&src.length()!=expected){
    src.delete();
    throw new Exception("Copied file size ("+src.length()+") does not match the "
     +"original ("+expected+") — refusing to install the wrong or partial file. "
     +"Pick it with the file picker instead.");}
   md.reset();
   try(InputStream in=new FileInputStream(src)){int n;while((n=in.read(buf))>0)md.update(buf,0,n);}
   return;}
  throw first!=null?first:new Exception("Cannot open file");}
 void hashCopy(File from,File to,MessageDigest md,byte[] buf)throws Exception{
  md.reset();
  try(InputStream in=new FileInputStream(from);OutputStream out=new FileOutputStream(to)){
   int n;while((n=in.read(buf))>0){out.write(buf,0,n);md.update(buf,0,n);}}}
 // ---------- Analyze / inspect ----------
 Job analyze(Uri uri)throws Exception{
  Job j=new Job();j.uri=uri;j.name=displayName(uri);
  File dir=new File(getCacheDir(),"job"+System.currentTimeMillis()+"_"+Math.abs(uri.hashCode()));dir.mkdirs();
  File src=new File(dir,"source.bin");j.sourceFile=src;
  byte[] buf=new byte[65536];MessageDigest md=MessageDigest.getInstance("SHA-256");
  copySource(uri,src,md,buf);
  StringBuilder sb=new StringBuilder();for(byte bb:md.digest())sb.append(String.format("%02x",bb));j.sha=sb.toString();
  if(src.length()==0)throw new Exception("Empty file");
  // Sniff content, not extension (handles .apk.1, octet-stream shares, renamed bundles).
  boolean isZip=false;try(InputStream in=new FileInputStream(src)){byte[] magic=new byte[4];
   if(in.read(magic)==4)isZip=magic[0]=='P'&&magic[1]=='K';}
  if(!isZip)throw new Exception("Not an APK/archive (no ZIP signature)");
  boolean hasManifest=false,hasNestedApk=false,bundleMarker=false;
  List<String> entryNames=new ArrayList<>();
  String romMeta=null,romProps=null,romScript=null,romBuildProp=null,xapkManifest=null;
  try(ZipFile z=new ZipFile(src)){Enumeration<? extends ZipEntry> en=z.entries();
   while(en.hasMoreElements()){ZipEntry ze=en.nextElement();
    String en2=ze.getName();String el=en2.toLowerCase(Locale.ROOT);
    if(entryNames.size()<30000)entryNames.add(en2);
    if(en2.equals("AndroidManifest.xml"))hasManifest=true;
    if(el.endsWith(".apk"))hasNestedApk=true;
    if(el.equals("toc.pb")||el.equals("info.json")||el.equals("manifest.json"))bundleMarker=true;
    // Small text entries that identify a ROM zip (capped reads).
    try{
     if(el.equals("manifest.json")&&xapkManifest==null)
      xapkManifest=new String(readN(z.getInputStream(ze),1048576),"UTF-8");
     else if(el.equals("payload_properties.txt")&&romProps==null)
      romProps=new String(readN(z.getInputStream(ze),65536),"UTF-8");
     else if(el.equals("meta-inf/com/android/metadata")&&romMeta==null)
      romMeta=new String(readN(z.getInputStream(ze),65536),"UTF-8");
     else if(el.equals("meta-inf/com/google/android/updater-script")&&romScript==null)
      romScript=new String(readN(z.getInputStream(ze),262144),"UTF-8");
     else if(romBuildProp==null&&(el.equals("system/build.prop")
        ||el.equals("build.prop")||el.equals("system/system/build.prop")
        ||el.equals("vendor/build.prop")||el.equals("product/build.prop")))
      romBuildProp=new String(readN(z.getInputStream(ze),262144),"UTF-8");
    }catch(Exception ignored){}}}
  // ROM/update zip? (payload.bin A/B OTA, recovery ROM, fastboot images)
  // Magisk modules and GApps zips classify NOT_ROM in RomUpdate and keep
  // flowing through the package path below, untouched.
  RomUpdate.Info rom=RomUpdate.analyze(j.name,entryNames,
   romMeta,romBuildProp,romScript,romProps);
  if(rom.kind!=RomUpdate.NOT_ROM){
   j.rom=rom;j.totalSize=src.length();
   j.label=!rom.romName.isEmpty()?rom.romName
    :j.name.replaceAll("(?i)\\.zip$","");
   j.version=!rom.display.isEmpty()?rom.display
    :!rom.version.isEmpty()?rom.version
    :!rom.android.isEmpty()?"Android "+rom.android:"?";
   j.pkg="rom:"+String.join(",",rom.devices);
   return j;}
  // A patched single APK may embed .apk assets — root manifest wins unless
  // this is really a bundle. Never drop the outer APK, never modify bytes.
  if(hasManifest&&!(bundleMarker&&hasNestedApk)){Part part=new Part();part.name=j.name.replaceAll("\\.1$","");part.file=src;part.size=src.length();j.parts.add(part);}
  else{
   // Bundle (XAPK/APKS/APKM/ZIP): random-access ZipFile extraction —
   // reliable for stored entries + entry comments (APKPure XAPKs) and
   // large bases, unlike streaming. XAPK manifest.json is authoritative:
   // split_apks lists exact files + base id; expansions are OBBs.
   String ln=j.name.toLowerCase(Locale.ROOT);
   j.bundleKind=ln.endsWith(".xapk")?"XAPK":ln.endsWith(".apks")?"APKS":
     ln.endsWith(".apkm")?"APKM":ln.endsWith(".apkx")?"APKX":"Bundle";
   Map<String,String> wanted=new LinkedHashMap<>(); // entry -> id
   Map<String,String> obbWanted=new LinkedHashMap<>();
   if(xapkManifest!=null)try{JSONObject mj=new JSONObject(xapkManifest);
    if(mj.has("split_apks")){j.bundleKind="XAPK";
     JSONArray sa=mj.getJSONArray("split_apks");
     for(int i=0;i<sa.length();i++){JSONObject o=sa.getJSONObject(i);
      wanted.put(o.getString("file").toLowerCase(Locale.ROOT),o.optString("id",""));}}
    if(mj.has("expansions")){JSONArray ex=mj.getJSONArray("expansions");
     for(int i=0;i<ex.length();i++){JSONObject o=ex.getJSONObject(i);
      String f=o.optString("file","");if(!f.isEmpty())
       obbWanted.put(f.toLowerCase(Locale.ROOT),o.optString("install_path",""));}}
   }catch(Exception ignored){wanted.clear();obbWanted.clear();}
   Set<String> used=new HashSet<>();long extracted=0;int count=0;
   long free=dir.getUsableSpace();
   try(ZipFile z=new ZipFile(src)){Enumeration<? extends ZipEntry> en=z.entries();
    while(en.hasMoreElements()){ZipEntry e=en.nextElement();if(e.isDirectory())continue;
     String el=e.getName().toLowerCase(Locale.ROOT);
     String baseName=new File(e.getName()).getName();
     String bl=baseName.toLowerCase(Locale.ROOT);
     boolean isApk=bl.endsWith(".apk")||bl.endsWith(".apk.1");
     boolean isObb=bl.endsWith(".obb");
     if(!wanted.isEmpty()&&!wanted.containsKey(el)&&!wanted.containsKey(bl)
        &&!obbWanted.containsKey(el)&&!obbWanted.containsKey(bl))continue;
     if(wanted.isEmpty()&&!(isApk||isObb))continue;
     if(++count>500)throw new Exception("Too many parts in archive (>500)");
     if(e.getSize()>0&&free>0&&extracted+e.getSize()>free)
      throw new Exception("Not enough free space to unpack this "+j.bundleKind
       +" ("+fmtSize(e.getSize())+" part, "+fmtSize(free)+" free). Free space and retry.");
     Part part=new Part();part.obb=isObb||obbWanted.containsKey(el)||obbWanted.containsKey(bl);
     String id=wanted.containsKey(el)?wanted.get(el):wanted.get(bl);
     part.base="base".equals(id);
     part.obbPath=obbWanted.containsKey(el)?obbWanted.get(el):
       (obbWanted.containsKey(bl)?obbWanted.get(bl):"");
     String unique=baseName.replaceAll("\\.1$","");int k=1;
     while(!used.add(unique.toLowerCase(Locale.ROOT)))unique=(k++)+"_"+unique;
     part.name=unique;part.file=new File(dir,unique);
     phase("unpacking "+j.bundleKind+" · "+unique+" · "+fmtSize(Math.max(0,e.getSize())));
     try(InputStream zin=z.getInputStream(e);OutputStream out=new FileOutputStream(part.file)){
      int n;while((n=zin.read(buf))>0){out.write(buf,0,n);extracted+=n;
       if(extracted>4L*1024*1024*1024)throw new Exception("Archive expands beyond 4 GB — refused");}}
     part.size=part.file.length();
     if(e.getSize()>0&&part.size!=e.getSize())
      throw new Exception("Part unpacked short: "+unique+" "+part.size+"/"+e.getSize()
       +" bytes — re-download the "+j.bundleKind+".");
     if(part.size>0)j.parts.add(part);}}
   if(!wanted.isEmpty()){
    int apkParts=0;for(Part part:j.parts)if(!part.obb)apkParts++;
    if(apkParts<wanted.size())throw new Exception(j.bundleKind+" manifest lists "
     +wanted.size()+" APK parts but only "+apkParts+" unpacked — file is incomplete.");}}
  if(j.parts.isEmpty())throw new Exception("No APK found inside (supported: APK, APKS, APKM, XAPK, APK+, ZIP)");
  readPartInfos(j);
  smartSelect(j);
  Part base=basePart(j);
  if(base!=null)readPackageInfo(j,base);
  for(Part part:j.parts)j.totalSize+=part.size;
  scan(j);return j;
 }
 Part basePart(Job j){
  // A config split whose archive info failed to parse has splitName
  // null and used to win "first base candidate", feeding the sheet a
  // split's versionCode. Rank instead: parsed package matching the
  // bundle majority, no splitName, not a config split, base.apk name,
  // then largest.
  Map<String,Integer> pkgCount=new HashMap<>();
  for(Part part:j.parts)if(!part.obb&&!part.pkg.isEmpty())
   pkgCount.merge(part.pkg,1,Integer::sum);
  String majority="";int majorityN=0;
  for(Map.Entry<String,Integer> e:pkgCount.entrySet())
   if(e.getValue()>majorityN){majorityN=e.getValue();majority=e.getKey();}
  Part best=null;long bestScore=-1;
  for(Part part:j.parts){if(part.obb)continue;
   String n=part.name.toLowerCase(Locale.ROOT);
   long score=0;
   if(!part.pkg.isEmpty()&&part.pkg.equals(majority))score+=400;
   else if(!part.pkg.isEmpty())score+=100;
   if(part.splitName==null)score+=200;
   if(configToken(n)==null)score+=200; else score-=300;
   if(part.base)score+=1000;
   if(n.equals("base.apk")||n.endsWith("_base.apk")||n.endsWith(".base.apk"))score+=150;
   if(part.versionCode>0)score+=50;
   score=score*1000000000L+Math.min(part.size,999999999L);
   if(score>bestScore){bestScore=score;best=part;}}
  return best;}
 void readPartInfos(Job j){
  for(Part part:j.parts){if(part.obb)continue;
   try{PackageInfo pi=getPackageManager().getPackageArchiveInfo(
     part.file.getAbsolutePath(),pmFlags());
    if(pi==null)continue;
    part.pkg=pi.packageName==null?"":pi.packageName;
    part.versionName=pi.versionName==null?"":pi.versionName;
    part.versionCode=Build.VERSION.SDK_INT>=28?pi.getLongVersionCode():pi.versionCode;
    part.signer=signerDigest(pi);
    if(pi.applicationInfo!=null)try{Object sn=pi.applicationInfo.getClass()
      .getField("splitName").get(pi.applicationInfo);
     if(sn!=null)part.splitName=String.valueOf(sn);}catch(Exception ignored){}
   }catch(Exception ignored){}}}
 // Config-split token from any common naming: split_config.X.apk,
 // config.X.apk, pkg.config.X.apk. Null = not a config split.
 String configToken(String lowerName){
  String n=lowerName;
  if(n.endsWith(".apk"))n=n.substring(0,n.length()-4);
  int i=n.indexOf("split_config.");if(i>=0)return n.substring(i+13);
  i=n.indexOf(".config.");if(i>=0)return n.substring(i+8);
  if(n.startsWith("config."))return n.substring(7);
  return null;}
 boolean isAbiToken(String t){return t.equals("arm64_v8a")||t.equals("armeabi_v7a")
  ||t.equals("armeabi")||t.equals("x86_64")||t.equals("x86");}
 boolean isDensityToken(String t){return t.endsWith("dpi");}
 boolean isLangToken(String t){return t.matches("[a-z]{2,3}(_[a-z]{2})?");}
 void smartSelect(Job j){if(!p.getBoolean("smart_splits",true))return;
  String abi=Build.SUPPORTED_ABIS.length>0?Build.SUPPORTED_ABIS[0]:"";
  String lang=Locale.getDefault().getLanguage();
  String density=densityName();
  // Inventory first: never deselect the last split of a required kind
  // (old code dropped every density split when none matched exactly,
  // and every language split except en/device — missing-split failures).
  boolean hasExactAbi=false,hasExactDensity=false,hasWantedLang=false;
  List<String> densities=new ArrayList<>();
  for(Part part:j.parts){String t=configToken(part.name.toLowerCase(Locale.ROOT));
   if(t==null)continue;
   if(isAbiToken(t)&&abi.replace('-','_').equals(t))hasExactAbi=true;
   if(isDensityToken(t)){densities.add(t);if(t.equals(density))hasExactDensity=true;}
   if(isLangToken(t)&&(t.equals(lang)||t.equals("en")))hasWantedLang=true;}
  String bestDensity=null;
  if(!hasExactDensity&&!densities.isEmpty()){
   int dev=dpiValue(density),bestScore=Integer.MAX_VALUE;
   for(String d:densities){int v=dpiValue(d);if(v<=0)continue;
    int score=v>=dev?v-dev:100000+(dev-v);
    if(score<bestScore){bestScore=score;bestDensity=d;}}}
  for(Part part:j.parts){
   if(part.obb)continue;
   String t=configToken(part.name.toLowerCase(Locale.ROOT));
   if(t==null){part.selected=true;continue;} // base/feature splits: always keep
   if(isAbiToken(t)){
    String want=abi.replace('-','_');
    if(hasExactAbi)part.selected=t.equals(want);
    else part.selected=t.equals("armeabi_v7a")||t.equals("armeabi")
      ||(want.startsWith("x86")&&t.equals("x86"));
   }else if(isDensityToken(t)){
    part.selected=t.equals("nodpi")||t.equals("anydpi")
      ||(hasExactDensity?t.equals(density):t.equals(bestDensity));
   }else if(isLangToken(t)){
    part.selected=!hasWantedLang||t.equals(lang)||t.equals("en");
   }else part.selected=true;}}
 int dpiValue(String d){if(d.equals("ldpi"))return 120;if(d.equals("mdpi"))return 160;
  if(d.equals("tvdpi"))return 213;if(d.equals("hdpi"))return 240;
  if(d.equals("xhdpi"))return 320;if(d.equals("xxhdpi"))return 480;
  if(d.equals("xxxhdpi"))return 640;return -1;}
 String densityName(){int d=getResources().getDisplayMetrics().densityDpi;
  if(d<=120)return "ldpi";if(d<=160)return "mdpi";if(d<=240)return "hdpi";
  if(d<=320)return "xhdpi";if(d<=480)return "xxhdpi";return "xxxhdpi";}
 int pmFlags(){int f=PackageManager.GET_PERMISSIONS|PackageManager.GET_META_DATA|PackageManager.GET_ACTIVITIES
   |PackageManager.GET_SERVICES|PackageManager.GET_RECEIVERS|PackageManager.GET_PROVIDERS;
  if(Build.VERSION.SDK_INT>=28)f|=PackageManager.GET_SIGNING_CERTIFICATES;
  else f|=PackageManager.GET_SIGNATURES;return f;}
 String signerDigest(PackageInfo pi){try{
   byte[] cert=null;
   if(Build.VERSION.SDK_INT>=28&&pi.signingInfo!=null){
    android.content.pm.Signature[] sigs=pi.signingInfo.getApkContentsSigners();
    if(sigs!=null&&sigs.length>0)cert=sigs[0].toByteArray();}
   else if(pi.signatures!=null&&pi.signatures.length>0)cert=pi.signatures[0].toByteArray();
   if(cert==null)return "";
   MessageDigest md=MessageDigest.getInstance("SHA-256");StringBuilder sb=new StringBuilder();
   for(byte bb:md.digest(cert))sb.append(String.format("%02x",bb));return sb.toString();
  }catch(Exception e){return "";}}
 void readPackageInfo(Job j,Part base){
  PackageInfo pi=getPackageManager().getPackageArchiveInfo(base.file.getAbsolutePath(),pmFlags());
  if(pi==null){ // archive re-parse failed: keep what readPartInfos got
   j.label=j.name;
   if(!base.pkg.isEmpty()){j.pkg=base.pkg;j.versionCode=base.versionCode;
    j.version=base.versionName.isEmpty()?"?":base.versionName;
    j.signerSha=base.signer;refreshInstalled(j);}
   return;}
  j.pkg=pi.packageName;j.version=pi.versionName==null?"?":pi.versionName;
  j.versionCode=Build.VERSION.SDK_INT>=28?pi.getLongVersionCode():pi.versionCode;
  if(pi.applicationInfo!=null){ApplicationInfo ai=pi.applicationInfo;
   ai.sourceDir=base.file.getAbsolutePath();ai.publicSourceDir=base.file.getAbsolutePath();
   j.label=String.valueOf(getPackageManager().getApplicationLabel(ai));
   if(j.label==null||j.label.isEmpty()||j.label.equals(j.pkg))j.label=j.name;
   try{j.icon=ai.loadIcon(getPackageManager());}catch(Exception e){}
   j.targetSdk=ai.targetSdkVersion;j.minSdk=ai.minSdkVersion;
   j.debuggable=(ai.flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0;
   j.testOnly=(ai.flags&ApplicationInfo.FLAG_TEST_ONLY)!=0;
   if(ai.metaData!=null&&(ai.metaData.containsKey("xposedmodule")||ai.metaData.containsKey("xposedminversion")))j.xposed=true;}
  if(pi.requestedPermissions!=null)j.perms=pi.requestedPermissions;
  j.signerSha=signerDigest(pi);
  StringBuilder ins=new StringBuilder();
  ins.append("Components: ").append(pi.activities==null?0:pi.activities.length).append(" activities, ")
     .append(pi.services==null?0:pi.services.length).append(" services, ")
     .append(pi.receivers==null?0:pi.receivers.length).append(" receivers, ")
     .append(pi.providers==null?0:pi.providers.length).append(" providers\n");
  if(pi.splitNames!=null&&pi.splitNames.length>0)
   ins.append("Declared splits: ").append(String.join(", ",pi.splitNames)).append("\n");
  ins.append(inspectZip(base.file));
  j.inspect=ins.toString();
  refreshInstalled(j);}
 void refreshInstalled(Job j){
  if(j.pkg==null||j.pkg.equals("?"))return;
  try{PackageInfo cur=getPackageManager().getPackageInfo(j.pkg,pmFlags());
   j.installedVersion=cur.versionName==null?"?":cur.versionName;
   j.installedCode=Build.VERSION.SDK_INT>=28?cur.getLongVersionCode():cur.versionCode;
   j.downgrade=VersionCompare.codeDowngrade(j.versionCode,j.installedCode);
   String curSigner=signerDigest(cur);
   j.sigMatch=(!curSigner.isEmpty()&&!j.signerSha.isEmpty())
     ?(curSigner.equals(j.signerSha)?1:0):-1;
  }catch(Exception e){j.installedCode=-1;j.installedVersion="";j.downgrade=false;j.sigMatch=-1;}}
 String inspectZip(File apk){StringBuilder s=new StringBuilder();
  long dex=0,res=0,assets=0,nativeSize=0,other=0;int dexCount=0;List<String> libs=new ArrayList<>();
  boolean v1=false;String alignNote="16 KB page alignment: no 64-bit native libs";
  try(ZipFile z=new ZipFile(apk)){Enumeration<? extends ZipEntry> en=z.entries();
   while(en.hasMoreElements()){ZipEntry e=en.nextElement();String n=e.getName();long sz=Math.max(0,e.getSize());
    if(n.matches("classes\\d*\\.dex")){dex+=sz;dexCount++;}
    else if(n.startsWith("res/")||n.equals("resources.arsc"))res+=sz;
    else if(n.startsWith("assets/"))assets+=sz;
    else if(n.startsWith("lib/")&&n.endsWith(".so")){nativeSize+=sz;libs.add(n);
     if(n.contains("arm64")||n.contains("x86_64")){
      try(InputStream in=z.getInputStream(e)){byte[] head=readN(in,65536);
       long a=elfLoadAlign(head);
       if(a>0)alignNote="16 KB page alignment: "+(a>=16384?"OK":"NOT aligned")+" (min LOAD align "+a+", "+new File(n).getName()+")";
      }catch(Exception ex){}}}
    else other+=sz;
    if(n.startsWith("META-INF/")&&(n.endsWith(".RSA")||n.endsWith(".DSA")||n.endsWith(".EC")))v1=true;}}
  catch(Exception e){return "Inspector: cannot read archive entries ("+e.getMessage()+")\n";}
  boolean sigBlock=false;
  try(RandomAccessFile raf=new RandomAccessFile(apk,"r");){
   long len=raf.length();int tail=(int)Math.min(len,70000);byte[] b=new byte[tail];
   raf.seek(len-tail);raf.readFully(b);
   sigBlock=new String(b,"ISO-8859-1").contains("APK Sig Block 42");}catch(Exception e){}
  s.append("Size breakdown: DEX ").append(fmtSize(dex)).append(" (").append(dexCount).append(" files), resources ")
   .append(fmtSize(res)).append(", assets ").append(fmtSize(assets)).append(", native ")
   .append(fmtSize(nativeSize)).append(", other ").append(fmtSize(other)).append("\n");
  s.append("Signing: ").append(v1?"v1 (JAR) ":"").append(sigBlock?"v2/v3/v4 signing block present":"no signing block found")
   .append(v1||sigBlock?"":" — unsigned or unrecognized").append("\n");
  s.append(alignNote).append("\n");
  if(!libs.isEmpty())s.append("Native libraries (").append(libs.size()).append("): ")
   .append(String.join(", ",libs)).append("\n");
  return s.toString();}
 byte[] readN(InputStream in,int max)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();
  byte[] b=new byte[8192];int n;while(o.size()<max&&(n=in.read(b,0,Math.min(b.length,max-o.size())))>0)o.write(b,0,n);
  return o.toByteArray();}
 long elfLoadAlign(byte[] h){try{
   if(h.length<64||h[0]!=0x7f||h[1]!='E'||h[2]!='L'||h[3]!='F'||h[4]!=2)return -1; // ELF64 only
   java.nio.ByteBuffer bb=java.nio.ByteBuffer.wrap(h).order(java.nio.ByteOrder.LITTLE_ENDIAN);
   long phoff=bb.getLong(32);int phentsize=bb.getShort(54)&0xffff;int phnum=bb.getShort(56)&0xffff;
   long min=Long.MAX_VALUE;
   for(int i=0;i<phnum;i++){int off=(int)(phoff+(long)i*phentsize);
    if(off+56>h.length)break;
    if(bb.getInt(off)==1){long align=bb.getLong(off+48);if(align>0)min=Math.min(min,align);}}
   return min==Long.MAX_VALUE?-1:min;}catch(Exception e){return -1;}}
 String manifestStrings(Job j){if(!j.manifestStrings.isEmpty())return j.manifestStrings;
  Part base=basePart(j);if(base==null)return "(no base APK)";
  try(ZipFile z=new ZipFile(base.file)){ZipEntry e=z.getEntry("AndroidManifest.xml");
   if(e==null)return "(no AndroidManifest.xml)";
   byte[] data=readN(z.getInputStream(e),2*1024*1024);
   Set<String> found=new TreeSet<>();
   // UTF-16LE printable runs (binary AXML string pool is usually UTF-16 or UTF-8)
   StringBuilder cur=new StringBuilder();
   for(int i=0;i+1<data.length;i+=2){char ch=(char)(data[i]&0xff);
    if(data[i+1]==0&&ch>=32&&ch<127)cur.append(ch);
    else{if(cur.length()>=4)found.add(cur.toString());cur.setLength(0);}}
   if(cur.length()>=4)found.add(cur.toString());
   cur.setLength(0);
   for(byte bb:data){char ch=(char)(bb&0xff);
    if(ch>=32&&ch<127)cur.append(ch);
    else{if(cur.length()>=6)found.add(cur.toString());cur.setLength(0);}}
   if(cur.length()>=6)found.add(cur.toString());
   StringBuilder out=new StringBuilder("Manifest strings ("+found.size()
    +", extracted from binary AXML pool — not a full XML decode):\n");
   for(String s:found)out.append(s).append("\n");
   j.manifestStrings=out.toString();return j.manifestStrings;
  }catch(Exception e){return "Manifest read failed: "+e.getMessage();}}
 void scan(Job j){int r=0;List<String> notes=new ArrayList<>();
  for(String perm:j.perms){String u=perm.toUpperCase(Locale.ROOT);
   if(u.contains("SMS")||u.contains("CALL_LOG")){r+=25;if(!notes.contains("sensitive messages/calls"))notes.add("sensitive messages/calls");}
   else if(u.contains("ACCESSIBILITY")){r+=30;notes.add("accessibility service");}
   else if(u.contains("SYSTEM_ALERT_WINDOW")){r+=15;notes.add("overlay");}
   else if(u.contains("REQUEST_INSTALL_PACKAGES")){r+=15;notes.add("can install apps");}
   else if(u.contains("QUERY_ALL_PACKAGES")){r+=8;notes.add("sees all apps");}
   else if(u.contains("RECORD_AUDIO")||u.contains("CAMERA")||u.contains("LOCATION")
        ||u.contains("READ_CONTACTS")||u.contains("BODY_SENSORS"))r+=6;}
  if(j.debuggable){r+=20;notes.add("debuggable build");}
  if(j.testOnly){r+=10;notes.add("test-only build");}
  if(j.sigMatch==0){r+=35;notes.add("signature mismatch vs installed");}
  if(j.downgrade){r+=10;notes.add("downgrade");}
  else if(kind(j)==3){r+=5;notes.add("older version name, same code");}
  if(j.targetSdk>0&&j.targetSdk<26){r+=15;notes.add("very old target SDK");}
  if(j.signerSha.isEmpty()){r+=10;notes.add("signer not readable");}
  j.risk=Math.min(100,r);
  j.riskNotes=notes.isEmpty()?"no high-risk signals (offline heuristic, not antivirus)"
   :String.join(", ",notes)+" (offline heuristic)";}
 String detailsText(Job j){refreshInstalled(j);StringBuilder s=new StringBuilder();
  s.append(j.label).append(" ").append(j.version).append(" (")
   .append(VersionCompare.fmtCode(j.versionCode)).append(")\n");
  s.append("Package: ").append(j.pkg).append("\nFile: ").append(j.name)
   .append("\nSize: ").append(fmtSize(j.totalSize)).append(" • parts: ").append(j.parts.size())
   .append("\nmin SDK ").append(j.minSdk).append(" • target SDK ").append(j.targetSdk)
   .append("\nDebuggable: ").append(j.debuggable).append(" • test-only: ").append(j.testOnly).append("\n");
  s.append(j.installedCode>=0?("Installed: "+j.installedVersion+" ("
    +VersionCompare.fmtCode(j.installedCode)+") — "+kindLine(j)+"\n")
    :"Not installed\n");
  s.append("Signature compared with installed copy: ").append(j.sigMatch==1?"match":j.sigMatch==0?"MISMATCH":"not applicable").append("\n");
  s.append("Signer SHA-256: ").append(j.signerSha.isEmpty()?"unreadable":j.signerSha).append("\n");
  s.append("Package SHA-256: ").append(j.sha).append("\n");
  s.append("Risk ").append(j.risk).append("/100 — ").append(j.riskNotes).append("\n");
  s.append(j.inspect);
  s.append("Parts:\n");for(Part part:j.parts)
   s.append(part.selected?"[x] ":"[ ] ").append(part.obb?"OBB ":"APK ").append(part.name)
    .append(" (").append(fmtSize(part.size)).append(")\n");
  s.append("Permissions (").append(j.perms.length).append("):\n");
  for(String perm:j.perms)s.append("• ").append(perm).append("\n");
  return s.toString();}
 void showDetails(Job j){Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
  LinearLayout sheet=new LinearLayout(this);sheet.setOrientation(LinearLayout.VERTICAL);
  GradientDrawable bg=grad(CARD,CARD2,28);bg.setStroke(Math.max(1,dp(1)),LINE);sheet.setBackground(bg);
  sheet.setPadding(dp(18),dp(16),dp(18),dp(12));sheet.addView(eyebrow("✦ DETAILS • "+VER));
  sheet.addView(tv(j.label,20,TEXT,true));
  ScrollView sv=new ScrollView(this);TextView body=tv(detailsText(j),12,MUT,false);
  body.setTextIsSelectable(true);sv.addView(body);
  sheet.addView(sv,new LinearLayout.LayoutParams(-1,(int)(getResources().getDisplayMetrics().heightPixels*0.55)));
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
  Button man=smallBtn("Manifest strings",false);
  man.setOnClickListener(v->body.setText(manifestStrings(j)));row.addView(man);
  Button cp=smallBtn("Copy SHA-256",false);cp.setOnClickListener(v->copyText("SHA-256",j.sha));row.addView(cp);
  Button close=smallBtn("Close",true);close.setOnClickListener(v->d.dismiss());row.addView(close);
  sheet.addView(row);d.setContentView(sheet);
  Window w=d.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
   WindowManager.LayoutParams lp=w.getAttributes();
   lp.width=(int)(getResources().getDisplayMetrics().widthPixels*0.94);lp.gravity=Gravity.CENTER;w.setAttributes(lp);}
  d.show();}

 // ---------- Install engines ----------
 String validate(Job j,List<Part> sel){refreshInstalled(j);
  if(sel.isEmpty())return "Select at least one APK part.";
  Part base=basePart(j);
  if(base!=null&&!sel.contains(base))
   return "The base APK ("+base.name+") is required — it can't be left out.";
  for(Part part:sel){
   if(part.file==null||part.file.length()<=0)
    return "Part is missing or empty: "+part.name+" — pick the file again.";
   if(!part.pkg.isEmpty()&&!j.pkg.equals("?")&&!part.pkg.equals(j.pkg))
    return "Mixed packages in one install: "+part.name+" is "+part.pkg
     +" but the base is "+j.pkg+". Nothing was installed or modified.";
   if(base!=null&&part!=base&&part.versionCode>0&&base.versionCode>0
      &&part.versionCode!=base.versionCode)
    return "Split version mismatch: "+part.name+" is version code "
     +VersionCompare.fmtCode(part.versionCode)+" but the base is "
     +VersionCompare.fmtCode(base.versionCode)+". Use splits from the same bundle.";
   if(base!=null&&part!=base&&!part.signer.isEmpty()&&!base.signer.isEmpty()
      &&!part.signer.equals(base.signer))
    return "Split signature mismatch: "+part.name+" is signed with a different key "
     +"than the base. Patched splits must all come from the same patched bundle. "
     +"Sleek never re-signs or modifies your files.";}
  String bl=p.getString("blacklist","");
  for(String b:bl.split(","))if(b.trim().equals(j.pkg))return "Blocked: "+j.pkg+" is on your blacklist.";
  if(p.getBoolean("scan",true)&&p.getBoolean("block_high_risk",false)&&j.risk>=70)
   return "Blocked: risk "+j.risk+"/100 (block high-risk is on in Settings → Safety).";
  if(p.getBoolean("block_unknown_sig",false)&&j.signerSha.isEmpty())
   return "Blocked: signer unknown/unreadable (gate on in Settings → Safety).";
  if(p.getBoolean("block_sig_mismatch",false)&&j.sigMatch==0)
   return "Blocked: signature mismatch (gate on in Settings → Safety). Uninstall the old copy first if you trust this file.";
  return null;}
 List<Part> selectedApks(Job j){List<Part> sel=new ArrayList<>();
  for(Part part:j.parts)if(part.selected&&!part.obb)sel.add(part);return sel;}
 String installErrorHelp(String msg){
  String m=msg==null?"":msg;
  if(m.contains("UPDATE_INCOMPATIBLE")||m.toLowerCase(Locale.ROOT).contains("signatures do not match")
     ||m.contains("INSTALL_FAILED_SHARED_USER_INCOMPATIBLE"))
   return "Different signature than the installed copy — Android refuses to update over it. "
    +"This is normal for Morphe/patched apps over the Play original. Uninstall the old copy "
    +"first (its app data is deleted), then install this file. Sleek never re-signs your APK. ["+m+"]";
  if(m.contains("MISSING_SPLIT")||m.contains("MISSING_REQUIRED_SPLIT"))
   return "A required split is missing. Re-open the bundle and keep All splits selected, "
    +"or use Smart. ["+m+"]";
  if(m.contains("VERSION_DOWNGRADE"))
   return "This is older than the installed copy. Uninstall the newer copy first, or use "
    +"Root mode with Allow downgrade. ["+m+"]";
  if(m.contains("NO_MATCHING_ABIS"))
   return "No split matches this phone's processor ("+(Build.SUPPORTED_ABIS.length>0?Build.SUPPORTED_ABIS[0]:"?")
    +"). Get the bundle build for this phone. ["+m+"]";
  if(m.contains("INSUFFICIENT_STORAGE"))
   return "Not enough free storage for this install. ["+m+"]";
  if(m.contains("OLDER_SDK")||m.contains("NEWER_SDK"))
   return "This app needs a different Android version than this phone has. ["+m+"]";
  if(m.contains("INVALID_APK")||m.contains("PARSE_FAILED")||m.contains("INSTALL_PARSE_FAILED"))
   return "Android couldn't parse this file — it may be corrupt or not a real APK/bundle. "
    +"Re-download it; Sleek did not modify it. ["+m+"]";
  if(m.contains("USER_RESTRICTED")||m.contains("INSTALL_BLOCKED")||m.contains("VERIFICATION"))
   return "Android blocked this install (verification/restriction). Root mode skips "
    +"the Play Protect scan by default and auto-retries with the verifier paused for "
    +"that one install (restored after) — if you still see this, update Sleek "
    +"Installer and Retry in Root mode. ["+m+"]";
  return m.isEmpty()?"Install failed — see History.":m;}
 boolean fatalInstallError(String out){
  String m=out==null?"":out;
  return m.contains("UPDATE_INCOMPATIBLE")||m.contains("VERSION_DOWNGRADE")
   ||m.contains("MISSING_SPLIT")||m.contains("NO_MATCHING_ABIS")
   ||m.contains("INSUFFICIENT_STORAGE")||m.contains("OLDER_SDK")||m.contains("NEWER_SDK")
   ||m.contains("INVALID_APK")||m.contains("PARSE_FAILED");}
 // Returns true if a guidance dialog was shown instead of a doomed install.
 boolean preflightGuidance(Job j){
  refreshInstalled(j);
  if(j.sigMatch==0){
   new AlertDialog.Builder(this).setTitle("Different signature — uninstall old copy first")
    .setMessage(j.label+" is signed with a different key than the installed copy "
     +j.installedVersion+". Android will not update over it — this is normal for "
     +"Morphe/patched apps installed over the Play original.\n\n"
     +"Fix: uninstall the old copy first (its app data is deleted), then tap Install "
     +"again. Sleek never modifies, strips, or re-signs your APK, and your splits are "
     +"installed exactly as they are.")
    .setPositiveButton("Uninstall old copy",(d,w)->{
     try{startActivity(new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+j.pkg)));}
     catch(Exception e){setStatus(e.getMessage());}})
    .setNegativeButton("Cancel",null).show();
   setStatus("Signature mismatch for "+j.pkg+" — uninstall old copy first, then install.");
   markResult(j,false,"✗ Different signature — uninstall the old copy first, then Retry.");
   toast("Different signature — uninstall old copy first");
   return true;}
  boolean rootDowngrade=p.getString("mode","Session (system)").startsWith("Root")
   &&p.getBoolean("downgrade",false);
  if(j.downgrade&&!rootDowngrade){
   new AlertDialog.Builder(this).setTitle("Older version than installed")
    .setMessage("Installed: "+j.installedVersion+"\nThis file: "+j.version
     +"\n\nAndroid blocks downgrades in Session installs. Uninstall the newer copy "
     +"first (app data is deleted), or switch Authorizer to Root and enable Allow downgrade.")
    .setPositiveButton("Uninstall newer copy",(d,w)->{
     try{startActivity(new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+j.pkg)));}
     catch(Exception e){setStatus(e.getMessage());}})
    .setNegativeButton("Cancel",null).show();
   markResult(j,false,"✗ Older than installed — uninstall the newer copy or use Root + Allow downgrade.");
   toast("Older version than installed");
   return true;}
  return false;}
 void sheetTerminal(boolean ok,String msg){
  sheetInstalling=false;biometricOk=false;sheetSucceeded=ok;
  if(activeSheetJob!=null&&msg!=null)markResult(activeSheetJob,ok,msg);
  // Queue removal is finishJob's job (it owns the toast/notification
  // wording); removing here first made finishJob report "not removed".
  if(sheetState!=null&&msg!=null)sheetState.setText(msg);
  if(sheetProg!=null)sheetProg.setVisibility(View.GONE);
  if(sheetInstallBtn!=null){sheetInstallBtn.setEnabled(true);
   sheetInstallBtn.setText(ok?"Open":"Retry");}
  if(sheetQueueBtn!=null){sheetQueueBtn.setEnabled(true);
   sheetQueueBtn.setVisibility(ok?View.GONE:View.VISIBLE);}
  if(sheetCancelBtn!=null)sheetCancelBtn.setText(ok?"Done":"Close");
  if(sheetDoneBtn!=null)sheetDoneBtn.setVisibility(View.GONE);
  if(sheetOpenBtn!=null)sheetOpenBtn.setVisibility(View.GONE);}
 void requestInstall(Job j,boolean auto){
  refreshInstalled(j);
  String err=validate(j,selectedApks(j));
  if(err!=null){setStatus(err);markResult(j,false,"✗ "+err);
   toast("Can't install "+j.label+" yet — stays in queue");
   notifyResult(j.pkg,"✗ Can't install "+j.label,err+"\nStill in the queue — open Sleek Installer to retry.");
   new AlertDialog.Builder(this).setTitle("Can't install yet").setMessage(err)
    .setPositiveButton("OK",null).show();return;}
  if(!auto&&p.getBoolean("confirm_install",true))showInstallPopup(j);
  else{if(preflightGuidance(j))return;
   doInstall(j,selectedApks(j),null,null,null);}}
 void doInstall(Job j,List<Part> sel,TextView state,ProgressBar prog,Button openBtn){
  String mode0=p.getString("mode","Session (system)");
  if(!mode0.startsWith("Root")&&!getPackageManager().canRequestPackageInstalls()){
   String msg="Allow Sleek Installer to install unknown apps first — opening that setting now. Then tap Install again.";
   setStatus(msg);markResult(j,false,"✗ "+msg);toast(msg);
   notifyResult(j.pkg,"✗ Install blocked: "+j.label,msg);
   sheetTerminal(false,msg);
   try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(Exception e){}
   return;}
  String ik=jobKey(j);synchronized(installingKeys){
   if(!installingKeys.add(ik)){toast("Already installing "+j.label);
     if(state!=null)state.setText("Already installing "+j.label+" — wait for that result.");
     return;}}
  startInstallTicker(ik);
  phase("preparing "+j.label+"…");
  String mode=p.getString("mode","Session (system)");
  if(mode.startsWith("Shizuku")){
   setStatus("Shizuku API isn't bundled in "+VER+" — honest gate, falling back to system session (Android will ask to confirm).");
   if(state!=null)state.setText("Shizuku gated (API not bundled) — using system session…");
   sessionInstallAsync(j,sel,state,prog,openBtn);}
  else if(mode.startsWith("Root"))
   new Thread(()->{String out=rootInstallSync(j,sel);
    boolean ok=out.toLowerCase(Locale.ROOT).contains("success")
      &&!out.toLowerCase(Locale.ROOT).contains("failure");
    if(ok||!p.getBoolean("smart_auth",true))synchronized(installingKeys){installingKeys.remove(ik);}
    if(ok){runOnUiThread(()->{setStatus("Root install "+j.label+": "+out.trim());
      sheetTerminal(true,"✓ "+verbDone(j)+" "+j.label+" "+j.version);
      finishJob(j,true,"✓ "+verbDone(j)+" "+j.label+" "+j.version);
      refreshInstalled(j);});}
    else if(fatalInstallError(out)||!p.getBoolean("smart_auth",true)){
     // Same failure would repeat in Session — explain once, clearly.
     String help=installErrorHelp(out.trim());
     runOnUiThread(()->{setStatus("Install failed: "+help);
      sheetTerminal(false,"✗ "+help);
      finishJob(j,false,"✗ Install failed: "+j.label+" — "+help);});}
    else{ // Smart authorization: Root failed — fall back to system session
     runOnUiThread(()->{setStatus("Root failed ("+out.trim()+") — falling back to system session for "+j.label);
      if(state!=null)state.setText("Root failed: "+out.trim()+"\nFalling back to system session — confirm in Android's dialog…");});
     sessionInstallAsync(j,sel,state,prog,openBtn);}}).start();
  else sessionInstallAsync(j,sel,state,prog,openBtn);}
 void sessionInstallAsync(Job j,List<Part> sel,TextView state,ProgressBar prog,Button openBtn){
  if(sysInstallerDisabled()){
   String msg="System installer is stopped, so Session confirmation can't show. Switch Authorizer to Root, or Restore system in Settings \u2192 Authorizer \u2192 Default installer.";
   setStatus(msg);markResult(j,false,"✗ "+msg);toast(msg);
   notifyResult(j.pkg,"✗ Install blocked: "+j.label,msg);
   sheetTerminal(false,msg);
   synchronized(installingKeys){installingKeys.remove(jobKey(j));}return;}
  new Thread(()->{long start=System.currentTimeMillis()-1000;try{sessionCommit(j,sel,state,prog);
    runOnUiThread(()->{setStatus("Session committed for "+j.label+" — confirm in the system dialog if shown.");
     if(state!=null)state.setText("Waiting for system confirmation… (result also lands in History)");});
    // Stall watchdog (start captured pre-commit so a fast receiver result isn't missed).
    while(System.currentTimeMillis()-start<90000){
     String rp=p.getString("last_session_pkg","");
     if(p.getLong("last_session_time",0)>start&&(j.pkg.equals(rp)||rp.isEmpty())){
      boolean ok=p.getBoolean("last_session_ok",false);
      String rmsg=p.getString("last_session_msg","");
      synchronized(installingKeys){installingKeys.remove(jobKey(j));}
      phase(ok?verbDone(j).toLowerCase(Locale.ROOT)+" ✓":"failed ✗");
      String doneMsg=ok?"✓ "+verbDone(j)+" "+j.label+" "+j.version:null;
      runOnUiThread(()->{refreshInstalled(j);
       sheetTerminal(ok,ok?doneMsg:"✗ "+installErrorHelp(rmsg));
       finishJob(j,ok,ok?doneMsg:"✗ Install failed: "+j.label+" — "+installErrorHelp(rmsg));
       setStatus(ok?doneMsg.substring(2):"Install failed: "+installErrorHelp(rmsg));});
      if(ok)handleObb(j,false);
      return;}
     Thread.sleep(250);}
    synchronized(installingKeys){installingKeys.remove(jobKey(j));}
    runOnUiThread(()->{String m="Still waiting on Android — confirm in the system dialog. If it installs, it leaves the queue automatically.";
     sheetTerminal(false,m);toast(m);});
   }catch(Exception e){synchronized(installingKeys){installingKeys.remove(jobKey(j));}
    phase("failed ✗ "+e.getMessage());
    runOnUiThread(()->{setStatus("session install failed: "+e.getMessage());
     sheetTerminal(false,"✗ "+installErrorHelp(e.getMessage()));
     finishJob(j,false,"✗ Install failed: "+j.label+" — "+installErrorHelp(e.getMessage()));});}}).start();}
 void sessionCommit(Job j,List<Part> sel,TextView state,ProgressBar prog)throws Exception{
  PackageInstaller pi=getPackageManager().getPackageInstaller();
  PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
  String loc=p.getString("location","Auto");
  if(loc.equals("Internal"))params.setInstallLocation(PackageInfo.INSTALL_LOCATION_INTERNAL_ONLY);
  else if(loc.equals("External"))params.setInstallLocation(PackageInfo.INSTALL_LOCATION_PREFER_EXTERNAL);
  if(!j.pkg.equals("?"))params.setAppPackageName(j.pkg);
  long total=0;for(Part part:sel){part.size=part.file.length();
   if(part.size<=0)throw new Exception("empty/missing part: "+part.name);total+=part.size;}
  params.setSize(total);phase("session · "+sel.size()+" parts · "+fmtSize(total));
  // Universal pattern: progress/result in OUR sheet, never hand off to the
  // stock installer popup. Ask Android for no user action; it only honours
  // that for eligible updates/owners, otherwise its confirmation is the OS's.
  if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(
   PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
  if(Build.VERSION.SDK_INT>=33)try{String src=p.getString("package_source","Local file");
   int sc=src.equals("Store")?PackageInstaller.PACKAGE_SOURCE_STORE
     :src.equals("Downloaded file")?PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE
     :src.equals("Other")?PackageInstaller.PACKAGE_SOURCE_OTHER
     :src.equals("Unspecified")?PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED
     :PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE;
   params.setPackageSource(sc);}catch(Exception e){}
  try{String reason=p.getString("install_reason","Unspecified");
   int rc=reason.equals("User")?4:reason.equals("Policy")?5:reason.equals("Device restore")?2:reason.equals("Device setup")?3:0;
   if(rc>0)params.getClass().getMethod("setInstallReason",int.class).invoke(params,rc);}catch(Exception e){}
  if(p.getBoolean("update_ownership",false))try{
   params.getClass().getMethod("setRequestUpdateOwnership",boolean.class).invoke(params,true);}catch(Exception e){}
  int sid=pi.createSession(params);PackageInstaller.Session s=pi.openSession(sid);
  byte[] buf=new byte[65536];long done=0;boolean committed=false;
  try{Set<String> usedNames=new HashSet<>();
   for(int pi2=0;pi2<sel.size();pi2++){Part part=sel.get(pi2);
    String wname=writeName(part,usedNames);long wrote=0;
    phase("writing part "+(pi2+1)+"/"+sel.size()+" · "+part.name+" · "+fmtSize(part.size));
    try(OutputStream out=s.openWrite(wname,0,part.size);InputStream in=new FileInputStream(part.file)){
     int n;while((n=in.read(buf))>0){out.write(buf,0,n);done+=n;wrote+=n;
      if(prog!=null&&total>0){final int pct=(int)(done*100/total);final String pn=part.name;
       runOnUiThread(()->{prog.setIndeterminate(false);prog.setMax(100);prog.setProgress(pct);
        if(state!=null)state.setText("writing "+pn+"… "+pct+"%");});}}
     out.flush();s.fsync(out);}
    if(wrote!=part.size)throw new Exception("short write "+part.name+": "+wrote+"/"+part.size+" bytes (session "+sid+")");}
   if(p.getBoolean("delete_after",false)&&j.uri!=null)
    p.edit().putString("pending_delete_uri",j.uri.toString()).putString("pending_delete_pkg",j.pkg).apply();
   p.edit().putString("pending_session_pkg",j.pkg).putInt("pending_session_id",sid)
    .putString("pending_session_verb",verbDone(j))
    .putString("pending_session_uri",j.uri==null?"":j.uri.toString())
    .putString("pending_session_sha",j.sha==null?"":j.sha)
    .putLong("pending_session_code",j.versionCode).commit();
   Intent intent=new Intent(this,InstallReceiver.class);
   PendingIntent pend=PendingIntent.getBroadcast(this,sid,intent,
    PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
   phase("committing session "+sid+"…");
   s.commit(pend.getIntentSender());committed=true;
   phase("verifying with android…");
  }catch(Exception e){try{s.abandon();}catch(Exception ignored){}
   throw new Exception("session "+sid+": "+e.getMessage());
  }finally{s.close();}}
 String writeName(Part part,Set<String> used){
  String n=new File(part.name==null?"part.apk":part.name).getName()
   .replaceAll("[^A-Za-z0-9._-]","_");
  if(!n.toLowerCase(Locale.ROOT).endsWith(".apk"))n+=".apk";
  String base=n;int k=1;while(!used.add(n.toLowerCase(Locale.ROOT)))
   n=base.replaceAll("(?i)\\.apk$","")+"_"+(k++)+".apk";
  return n;}
 String shellQuote(String s){return "'"+s.replace("'","'\\''")+"'";}
 String rootFlags(){
  StringBuilder f=new StringBuilder();
  if(p.getBoolean("replace",true))f.append(" -r");
  if(p.getBoolean("downgrade",false))f.append(" -d");
  if(p.getBoolean("allow_test",false))f.append(" -t");
  if(p.getBoolean("grant_perms",false))f.append(" -g");
  if(p.getBoolean("bypass_low_target",false)&&Build.VERSION.SDK_INT>=34)f.append(" --bypass-low-target-sdk-block");
  if(!p.getBoolean("verification",false))f.append(" --skip-verification");
  String loc=p.getString("location","Auto");
  if(loc.equals("Internal"))f.append(" --install-location 1");
  else if(loc.equals("External"))f.append(" --install-location 2");
  if(p.getBoolean("all_users",false))f.append(" --user all");
  else{String tu=p.getString("target_user","").trim();
   if(tu.matches("[0-9]+"))f.append(" --user ").append(tu);}
  if(p.getBoolean("dont_kill",false))f.append(" --dont-kill");
  if(p.getBoolean("instant_app",false))f.append(" --instant");
  if(p.getBoolean("force_queryable",false))f.append(" --force-queryable");
  if(p.getBoolean("update_ownership",false))f.append(" --request-update-ownership");
  String reason=p.getString("install_reason","Unspecified");
  int rc=reason.equals("User")?4:reason.equals("Policy")?5:reason.equals("Device restore")?2:reason.equals("Device setup")?3:0;
  if(rc>0)f.append(" --install-reason ").append(rc);
  String installer=p.getString("installer_pkg","").trim();
  if(installer.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+"))f.append(" -i ").append(installer);
  return f.toString();}
 // NOTE: `pm install-multiple` does NOT exist on-device (adb client only) —
 // it fails with "Unknown command: install-multiple". Single APK uses
 // `pm install`; splits use an install session:
 //   pm install-create <flags> -S <total>   -> Success: created install session [N]
 //   pm install-write -S <size> N <name> <path>   (per split)
 //   pm install-commit N                    (pm install-abandon N on failure)
 // Files are staged to /data/local/tmp first: pm (shell/system) often cannot
 // read this app's private cache under SELinux.
 // Root install, fast path (v3.5.8): --skip-verification by default so
 // installs don't sit in the Play Protect scan; verified-first is a
 // Settings toggle. Verification failures still auto-retry:
 // pm install as root STILL runs the package verifier, so an app Play
 // Protect has flagged (e.g. Sleek Hub "hostile downloader") dies with
 // INSTALL_FAILED_VERIFICATION_FAILURE even in Root mode unless the
 // Package verification toggle was manually turned off first. The user
 // already chose Root + tapped Install, so retry automatically:
 //   1. normal flags
 //   2. + --skip-verification
 //   3. verifier settings temporarily off (saved + restored via trap)
 // Only a verification failure triggers a retry; every other failure
 // (signature, downgrade, splits...) returns immediately, unchanged.
 String rootInstallSync(Job j,List<Part> sel){
  // Stage once: retries reuse the staged copies instead of re-copying
  // every part (the old flow copied the whole APK up to 3 times).
  String stage="/data/local/tmp/sleek-"+System.currentTimeMillis();
  String out=rootAttemptSync(j,sel,"",false,stage,false);
  if(isVerificationFailure(out)&&!rootFlags().contains("--skip-verification")){
   phase("verification blocked · retrying root with --skip-verification…");
   recordHistory("Root: "+j.label+" verification-blocked, retrying --skip-verification");
   out=rootAttemptSync(j,sel," --skip-verification",false,stage,true);}
  if(isVerificationFailure(out)){
   phase("still verification-blocked · retrying with verifier paused…");
   recordHistory("Root: "+j.label+" still verification-blocked, retrying verifier-off");
   out=rootAttemptSync(j,sel," --skip-verification",true,stage,true);}
  if(isVerificationFailure(out)){
   // Last shot: verifier paused and NO --skip-verification flag, in
   // case a ROM build's verifier path chokes on the flag itself.
   phase("still verification-blocked \u00b7 final retry, verifier paused, no skip flag\u2026");
   recordHistory("Root: "+j.label+" still verification-blocked, final retry verifier-off no-skip");
   out=rootAttemptSync(j,sel," --no-skip-verification",true,stage,true);}
  if(!out.toLowerCase(Locale.ROOT).contains("success"))
   try{runSu("rm -rf "+shellQuote(stage));}catch(Exception ignored){}
  return out;}
 boolean isVerificationFailure(String out){
  String m=out==null?"":out;
  return m.contains("INSTALL_FAILED_VERIFICATION_FAILURE")
   ||m.contains("VERIFICATION_FAILURE");}
 String rootAttemptSync(Job j,List<Part> sel,String extraFlags,boolean verifierOff,String stage,boolean reuseStage){
  // Split injection, hardened:
  //  - actual file lengths (never stale part.size) for -S total + per-part -S
  //  - original split names preserved (sanitized, unique) as install-write name
  //  - staged to /data/local/tmp, dir 755/files 644, staged size verified
  //    in-shell before create; any mismatch aborts with the exact part
  //  - every install-write checked; failure abandons session + reports
  //    part name/size/session/pm output. Commit failure also abandons.
  try{
   for(Part part:sel){part.size=part.file.length();
    if(part.size<=0)return "Failure [empty/missing part "+part.name+"]";}
   long total=0;for(Part part:sel)total+=part.size;
   phase("root · staging "+sel.size()+" parts · "+fmtSize(total));
   Set<String> used=new HashSet<>();List<String> names=new ArrayList<>(),staged=new ArrayList<>();
   StringBuilder cmd=new StringBuilder();
   if(!reuseStage)cmd.append("mkdir -p ").append(shellQuote(stage))
      .append(" && chmod 755 ").append(shellQuote(stage)).append(" || exit 1; ");
   for(int i=0;i<sel.size();i++){Part part=sel.get(i);
    String name=writeName(part,used);names.add(name);
    String dest=stage+"/"+name;staged.add(dest);
    if(reuseStage)continue;
    cmd.append("cp ").append(shellQuote(part.file.getAbsolutePath())).append(" ")
       .append(shellQuote(dest))
       .append(" && chmod 644 ").append(shellQuote(dest))
       .append(" || { echo ").append(shellQuote("Failure [stage cp "+part.name+"]"))
       .append("; exit 1; }; ")
       .append("SZ=$(stat -c %s ").append(shellQuote(dest)).append(" 2>/dev/null); ")
       .append("if [ \"$SZ\" != \"").append(part.size).append("\" ]; then echo ")
       .append(shellQuote("Failure [staged size mismatch "+part.name+" expected "+part.size+" got "))
       .append("\"$SZ\"']'; exit 1; fi; ");}
   String flags=rootFlags()+extraFlags;
  if(extraFlags.contains("--no-skip-verification"))
   flags=flags.replace(" --skip-verification","").replace(" --no-skip-verification","");
   if(verifierOff){
    // Pause Play Protect package verification for this one install only.
    // Original values saved; trap restores them on ANY exit path
    // (success, write failure, commit failure) — never left off.
    cmd.append("OLD1=$(settings get global package_verifier_enable); ")
       .append("OLD2=$(settings get global verifier_verify_adb_installs); ")
       .append("restore_verifier(){ ")
       .append("if [ \"$OLD1\" = null ] || [ -z \"$OLD1\" ]; then settings delete global package_verifier_enable >/dev/null 2>&1; ")
       .append("else settings put global package_verifier_enable \"$OLD1\" >/dev/null 2>&1; fi; ")
       .append("if [ \"$OLD2\" = null ] || [ -z \"$OLD2\" ]; then settings delete global verifier_verify_adb_installs >/dev/null 2>&1; ")
       .append("else settings put global verifier_verify_adb_installs \"$OLD2\" >/dev/null 2>&1; fi; }; ")
       .append("trap restore_verifier EXIT; ")
       .append("settings put global package_verifier_enable 0; ")
       .append("settings put global verifier_verify_adb_installs 0; ")
       .append("echo 'verifier paused for this install (restored after)'; ");}
   if(sel.size()==1){
    phase("root · pm install "+names.get(0));
    cmd.append("echo 'installing with Android'; OUT=$(pm install").append(flags).append(" ")
       .append(shellQuote(staged.get(0))).append(" 2>&1); RC=$?; echo \"$OUT\"; ");
   }else{
    phase("root · creating session · "+fmtSize(total));
    cmd.append("OUT=$(pm install-create").append(flags).append(" -S ").append(total)
       .append(" 2>&1); echo \"$OUT\"; ");
    cmd.append("SID=$(echo \"$OUT\" | sed -n 's/.*\\[\\([0-9][0-9]*\\)\\].*/\\1/p'); ");
    cmd.append("if [ -z \"$SID\" ]; then echo 'Failure [install-create gave no session]'; exit 1; fi; echo \"session $SID\"; ");
    for(int i=0;i<sel.size();i++){Part part=sel.get(i);
     cmd.append("echo ").append(shellQuote("writing part "+(i+1)+"/"+sel.size()+" "+names.get(i)+" "+part.size+" bytes"))
        .append("; WOUT=$(pm install-write -S ").append(part.size)
        .append(" \"$SID\" ").append(shellQuote(names.get(i))).append(" ")
        .append(shellQuote(staged.get(i))).append(" 2>&1); WRC=$?; echo \"$WOUT\"; ")
        .append("if [ $WRC -ne 0 ]; then pm install-abandon \"$SID\" >/dev/null 2>&1; echo ")
        .append(shellQuote("Failure [install-write "+names.get(i)+" ("+part.size+" bytes) session "))
        .append("\"$SID\"']'; exit 1; fi; ");}
    cmd.append("echo 'installing with Android (committing session)'; OUT=$(pm install-commit \"$SID\" 2>&1); RC=$?; echo \"$OUT\"; ")
       .append("if [ $RC -ne 0 ]; then pm install-abandon \"$SID\" >/dev/null 2>&1; fi; ");
   }
   // Clean the stage in this same su call on success; on failure it
   // stays staged for the retry, rootInstallSync cleans up at the end.
   cmd.append("case \"$OUT\" in *[Ss]uccess*) rm -rf ").append(shellQuote(stage))
      .append(";; esac; exit ${RC:-0}");
   String out=runSuLive(cmd.toString());
   boolean ok=out.toLowerCase(Locale.ROOT).contains("success")
     &&!out.toLowerCase(Locale.ROOT).contains("failure");
   phase(ok?"installed ✓":"root failed ✗");
   recordHistory("Root: "+j.label+" "+j.version+" — "+(ok?"installed":"FAILED: "+out.trim()));
   if(ok){handleObb(j,true);deleteSourceIfEnabled(j);
    if(p.getBoolean("dexopt",false)&&!j.pkg.equals("?")){
     // DexOpt can take minutes; it used to run before the success
     // screen, so a finished install looked stuck on Installing.
     final String dpkg=j.pkg;
     new Thread(()->{try{String dx=runSu("cmd package compile -m speed -f "+shellQuote(dpkg));
       recordHistory("DexOpt "+dpkg+": "+dx.trim());
       runOnUiThread(()->setStatus("DexOpt done: "+dpkg));
      }catch(Exception e){recordHistory("DexOpt "+dpkg+" failed: "+e.getMessage());}}).start();}}
   return out;
  }catch(Exception e){phase("root failed ✗ "+e.getMessage());
   recordHistory("Root: "+j.label+" — FAILED: "+e.getMessage());return "Error: "+e.getMessage();}}
 String suPath=null;
 // Bare "su" is not always on an app's PATH (emulator: /system/xbin/su;
 // some ROMs: /sbin/su). Resolve once, fall back to PATH lookup.
 String suCmd(){if(suPath!=null)return suPath;
  for(String c:new String[]{"/system/xbin/su","/system/bin/su","/sbin/su",
    "/debug_ramdisk/su","/data/adb/magisk/magisk"})
   if(new File(c).exists()){suPath=c;return c;}
  suPath="su";return suPath;}
 String runSu(String cmd)throws Exception{return runSu(cmd,false);}
 String runSuLive(String cmd)throws Exception{return runSu(cmd,true);}
 String runSu(String cmd,boolean live)throws Exception{
  ProcessBuilder pb=new ProcessBuilder(suCmd(),"-c",cmd);pb.redirectErrorStream(true);
  java.lang.Process pr=pb.start();
  final byte[][] holder=new byte[1][];
  Thread reader=new Thread(()->{try{
    if(live){StringBuilder sb=new StringBuilder();
     BufferedReader br=new BufferedReader(new InputStreamReader(pr.getInputStream(),"UTF-8"));
     String line;while((line=br.readLine())!=null){sb.append(line).append("\n");
      String t=line.trim();
      if(t.startsWith("writing part")||t.startsWith("installing with Android")
        ||t.startsWith("verifier paused")||t.startsWith("session "))
       phase(t+"…");}
     holder[0]=sb.toString().getBytes("UTF-8");}
    else holder[0]=readAll(pr.getInputStream());
   }catch(Exception e){holder[0]=new byte[0];}});
  reader.start();
  if(!pr.waitFor(180,java.util.concurrent.TimeUnit.SECONDS)){
   try{pr.destroyForcibly();}catch(Exception ignored){}
   throw new Exception("root command timed out after 180s — a Magisk/KernelSU "
    +"grant prompt may be waiting, or root is unavailable");}
  reader.join(5000);
  return holder[0]==null?"":new String(holder[0],"UTF-8");}
 byte[] readAll(InputStream in)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();
  byte[] b=new byte[4096];int n;while((n=in.read(b))>0)o.write(b,0,n);return o.toByteArray();}
 void handleObb(Job j,boolean rootOk){
  List<Part> obbs=new ArrayList<>();for(Part part:j.parts)if(part.selected&&part.obb)obbs.add(part);
  if(obbs.isEmpty())return;
  new Thread(()->{for(Part part:obbs){try{
    if(rootOk){String dest="/sdcard/Android/obb/"+j.pkg;
     String out=runSu("mkdir -p "+shellQuote(dest)+" && cp "+shellQuote(part.file.getAbsolutePath())
      +" "+shellQuote(dest+"/"+part.name));
     runOnUiThread(()->setStatus("OBB placed via root at "+dest+"/"+part.name+" "+out.trim()));}
    else{File destDir=new File(getExternalFilesDir(null),"obb/"+j.pkg);destDir.mkdirs();
     File dest=new File(destDir,part.name);
     try(InputStream in=new FileInputStream(part.file);OutputStream out=new FileOutputStream(dest)){
      byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);}
     runOnUiThread(()->setStatus("OBB staged at "+dest.getAbsolutePath()
      +" — scoped storage blocks writing Android/obb/"+j.pkg+"/ directly without root; move it there if the game can't find it."));}
   }catch(Exception e){runOnUiThread(()->setStatus("OBB copy failed: "+e.getMessage()));}}}).start();}
 void deleteSourceIfEnabled(Job j){if(!p.getBoolean("delete_after",false)||j.uri==null)return;
  try{boolean ok=DocumentsContract.deleteDocument(getContentResolver(),j.uri);
   runOnUiThread(()->setStatus("Delete-after-install: "+(ok?"source deleted":"provider refused delete (common for file-manager shares)")));
  }catch(Exception e){runOnUiThread(()->setStatus("Delete-after-install refused: "+e.getMessage()));}}
 static int notifyId(String pkg){
  return 4200+(pkg==null?0:(pkg.hashCode()&0x3FFF));}
 void notifyResult(String pkg,String title,String body){
  if(!p.getBoolean("notifications",true))return;
  try{NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
   if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(
    new NotificationChannel("installs","Install results",NotificationManager.IMPORTANCE_DEFAULT));
   Notification.Builder nb=Build.VERSION.SDK_INT>=26
    ?new Notification.Builder(this,"installs"):new Notification.Builder(this);
   Intent open=new Intent(this,MainActivity.class);
   open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   PendingIntent pi=PendingIntent.getActivity(this,notifyId(pkg),open,
    PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
   nb.setSmallIcon(R.drawable.ic_stat_fox).setContentTitle(title)
    .setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
    .setAutoCancel(true).setContentIntent(pi);
   nm.notify(notifyId(pkg),nb.build());}catch(Exception e){}}
 // Per-item queue result: the queue card shows it, Retry appears on
 // failure. markResult only records; finishJob is the full terminal
 // path for a real install attempt (toast + notification + auto-remove
 // on success when that setting is on — it is by default; failure
 // always stays in the queue for retry).
 void markResult(Job j,boolean ok,String msg){
  j.lastOk=ok?1:0;j.lastResult=msg;j.lastAt=System.currentTimeMillis();}
 void finishJob(Job j,boolean ok,String msg){
  Runnable r=()->{markResult(j,ok,msg);
   boolean removed=ok&&removeFromQueue(j);
   String toastMsg=msg+(ok?(removed?" — removed from queue":"")
     :" — stays in queue, tap Retry");
   if(ok)toast(toastMsg);
   else Toast.makeText(this,toastMsg,Toast.LENGTH_LONG).show();
   notifyResult(j.pkg,msg,j.pkg+" "+j.version
    +(ok?(removed?"\nRemoved from queue.":"")
        :"\nStill in the queue — open Sleek Installer to retry."));
   buildKeepScroll();};
  if(Looper.myLooper()==Looper.getMainLooper())r.run();
  else runOnUiThread(r);}
 void recordHistory(String s){if(!p.getBoolean("history_enabled",true))return;
  String h=p.getString("history","");
  String[] lines=(System.currentTimeMillis()+"|"+s+"\n"+h).split("\n");
  StringBuilder sb=new StringBuilder();
  for(int i=0;i<Math.min(100,lines.length);i++)if(!lines[i].trim().isEmpty())sb.append(lines[i]).append("\n");
  p.edit().putString("history",sb.toString()).apply();}
 void batchInstall(){if(batchRunning)return;batchRunning=true;build();
  List<Job> jobs=new ArrayList<>(queue);
  new Thread(()->{int ok=0,fail=0;List<Job> doneJobs=new ArrayList<>(),failedJobs=new ArrayList<>();try{
   for(int pass=0;pass<2;pass++){
   List<Job> runJobs=pass==0?jobs:new ArrayList<>(failedJobs);
   if(pass==1){if(!p.getBoolean("queue_retry",false)||failedJobs.isEmpty())break;
    failedJobs.clear();fail=0;
    runOnUiThread(()->setStatus("Batch retrying failures once…"));}
   for(Job j:runJobs){List<Part> sel=selectedApks(j);String err=validate(j,sel);
    if(err!=null){fail++;failedJobs.add(j);
     runOnUiThread(()->setStatus("Batch skip "+j.label+": "+err));
     finishJob(j,false,"✗ Skipped "+j.label+": "+err);continue;}
    refreshInstalled(j);
    if(j.sigMatch==0){fail++;failedJobs.add(j);runOnUiThread(()->setStatus(
      "Batch skip "+j.label+": different signature — uninstall old copy first."));
     finishJob(j,false,"✗ Skipped "+j.label+": different signature — uninstall the old copy first, then Retry.");continue;}
    runOnUiThread(()->setStatus("Batch: installing "+j.label+"…"));
    String mode=p.getString("mode","Session (system)");
    String rootOut=mode.startsWith("Root")?rootInstallSync(j,sel):"";
    if(mode.startsWith("Root")&&rootOut.toLowerCase(Locale.ROOT).contains("success")
       &&!rootOut.toLowerCase(Locale.ROOT).contains("failure")){ok++;doneJobs.add(j);
     finishJob(j,true,"✓ "+verbDone(j)+" "+j.label+" "+j.version);}
    else if(mode.startsWith("Root")&&!p.getBoolean("smart_auth",true)){fail++;failedJobs.add(j);
     finishJob(j,false,"✗ Install failed: "+j.label+" — "+installErrorHelp(rootOut.trim()));}
    else{ // Session, or Root failed -> system-session fallback
     if(mode.startsWith("Root"))runOnUiThread(()->setStatus("Batch: root failed for "+j.label+" — falling back to system session"));
     long start=System.currentTimeMillis();
     try{sessionCommit(j,sel,null,null);
      boolean done=false;
      while(System.currentTimeMillis()-start<180000){
       if(p.getLong("last_session_time",0)>start&&j.pkg.equals(p.getString("last_session_pkg",""))){
        if(p.getBoolean("last_session_ok",false)){ok++;doneJobs.add(j);handleObb(j,false);
         finishJob(j,true,"✓ "+verbDone(j)+" "+j.label+" "+j.version);}
        else{fail++;failedJobs.add(j);
         finishJob(j,false,"✗ Install failed: "+j.label+" — "
          +installErrorHelp(p.getString("last_session_msg","")));}
        done=true;break;}
       Thread.sleep(250);}
      if(!done){fail++;failedJobs.add(j);runOnUiThread(()->setStatus("Batch: timed out waiting for "+j.label+" — moving on."));
       finishJob(j,false,"✗ Timed out waiting for Android: "+j.label);}
     }catch(Exception e){fail++;failedJobs.add(j);runOnUiThread(()->setStatus("Batch failed "+j.label+": "+e.getMessage()));
      finishJob(j,false,"✗ Install failed: "+j.label+" — "+e.getMessage());}}}}
   runOnUiThread(()->{for(Job dj:doneJobs)removeFromQueue(dj);});
   final int fok=ok,ffail=fail;
   runOnUiThread(()->{batchRunning=false;
    String m="Batch done: "+fok+" installed, "+ffail+" failed/skipped"
     +(ffail>0?" — failures stay in the queue with Retry.":"");
    setStatus(m);toast(m);build();});
   }catch(Exception e){runOnUiThread(()->{batchRunning=false;setStatus("Batch stopped: "+e.getMessage());build();});}
   finally{batchRunning=false;}
  }).start();}

 // ---------- Apps manager / extractor ----------
 void appsTab(){
  // Category-first Apps (v3.6.2): one full app list cached once, then
  // category + search filter it in place — switching categories is
  // instant, counts are real, and Disabled includes system-disabled
  // apps (the old chip row hid them and squeezed 5 buttons into a row).
  String chip=p.getString("app_chip","All");
  LinearLayout c=card("Installed apps");
  c.addView(tv("Tap an app for details. Extract copies its APK/APKS to Downloads.",13,MUT,false));
  EditText search=new EditText(this);search.setBackground(glassBg(20));search.setPadding(dp(16),dp(14),dp(16),dp(14));
  search.setHint("Search name or package");search.setText(appFilter);search.setTextColor(TEXT);search.setHintTextColor(MUT);
  search.setSingleLine(true);search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
  search.setOnEditorActionListener((v,a,e)->{appFilter=search.getText().toString().trim().toLowerCase(Locale.ROOT);buildKeepScroll();return true;});
  c.addView(search);
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
  Button go=smallBtn("Search",true);go.setOnClickListener(v->{appFilter=search.getText().toString().trim().toLowerCase(Locale.ROOT);buildKeepScroll();});row.addView(go);
  Button clr=smallBtn("Clear",false);clr.setEnabled(!appFilter.isEmpty());
  clr.setOnClickListener(v->{appFilter="";buildKeepScroll();});row.addView(clr);
  c.addView(row);
  // counts from the full cache; "…" until first load finishes
  int[] counts=new int[4];
  if(appCache!=null)for(ApplicationInfo ai:appCache){counts[0]++;
   if((ai.flags&ApplicationInfo.FLAG_SYSTEM)!=0)counts[2]++;else counts[1]++;
   if(!ai.enabled)counts[3]++;}
  String[] chipNames={"All","User","System","Disabled"};
  String[] chipIcons={"▣","◎","⬢","⊘"};
  String[] chipDesc={"Every installed app","Apps you installed","Built into the ROM","Turned off apps"};
  LinearLayout[] tiles=new LinearLayout[4];
  for(int i=0;i<4;i++){final String cn=chipNames[i];
   tiles[i]=categoryTile(chipIcons[i],cn,chipDesc[i],
    appCache==null?"…":counts[i]+"",chip.equals(cn));
   tiles[i].setOnClickListener(v->{haptic(v);
    p.edit().putString("app_chip",cn).apply();buildKeepScroll();});}
  c.addView(eyebrow("Category"));
  categoryGrid(c,tiles);
  choice(c,"Sort apps","app_sort",new String[]{"Name","Size","Installed date"},"Name");
  LinearLayout dirRow=new LinearLayout(this);dirRow.setOrientation(LinearLayout.HORIZONTAL);
  Button dirB=smallBtn(p.getBoolean("app_sort_desc",false)?"Descending ↓ — tap for ascending":"Ascending ↑ — tap for descending",false);
  dirB.setOnClickListener(v->{p.edit().putBoolean("app_sort_desc",!p.getBoolean("app_sort_desc",false)).apply();
   appCache=null;buildKeepScroll();});dirRow.addView(dirB);c.addView(dirRow);
  if(appCache==null){LinearLayout lc=card(null);
   lc.addView(tv("Loading apps…",14,TEXT,true));
   lc.addView(tv("Reading the full installed list once — categories and search then filter instantly.",12,MUT,false));
   new Thread(()->{List<ApplicationInfo> out=new ArrayList<>(
     getPackageManager().getInstalledApplications(0));
    String sort=p.getString("app_sort","Name");
    if(sort.equals("Size"))Collections.sort(out,(a,b)->Long.compare(new File(b.sourceDir).length(),new File(a.sourceDir).length()));
    else if(sort.equals("Installed date"))Collections.sort(out,(a,b)->{
     long ta=0,tb=0;try{ta=getPackageManager().getPackageInfo(a.packageName,0).firstInstallTime;}catch(Exception e){}
     try{tb=getPackageManager().getPackageInfo(b.packageName,0).firstInstallTime;}catch(Exception e){}
     return Long.compare(tb,ta);});
    else Collections.sort(out,(a,b)->String.valueOf(getPackageManager().getApplicationLabel(a))
     .compareToIgnoreCase(String.valueOf(getPackageManager().getApplicationLabel(b))));
    if(p.getBoolean("app_sort_desc",false))Collections.reverse(out);
    appCache=out;runOnUiThread(()->{if(tab==2)buildKeepScroll();});}).start();return;}
  // filter copy: category, then search
  List<ApplicationInfo> shownList=new ArrayList<>();
  for(ApplicationInfo ai:appCache){
   boolean isSys=(ai.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
   if(chip.equals("User")&&isSys)continue;
   if(chip.equals("System")&&!isSys)continue;
   if(chip.equals("Disabled")&&ai.enabled)continue;
   if(!appFilter.isEmpty()){
    String label=String.valueOf(getPackageManager().getApplicationLabel(ai));
    if(!label.toLowerCase(Locale.ROOT).contains(appFilter)
      &&!ai.packageName.toLowerCase(Locale.ROOT).contains(appFilter))continue;}
   shownList.add(ai);}
  LinearLayout head=card(null);
  head.addView(tv(chip+"  •  "+shownList.size()+" apps"
   +(appFilter.isEmpty()?"":"  •  “"+appFilter+"”"),15,TEXT,true));
  head.addView(tv(shownList.size()>60
   ?"Showing the first 60 — search above to narrow it down."
   :"Sorted by "+p.getString("app_sort","Name").toLowerCase(Locale.ROOT)
    +(p.getBoolean("app_sort_desc",false)?", descending.":", ascending."),12,MUT,false));
  if(shownList.isEmpty()){LinearLayout ec=card(null);
   ec.addView(tv("No apps match",15,TEXT,true));
   ec.addView(tv(appFilter.isEmpty()
    ?"Nothing in the "+chip+" category on this device."
    :"No "+chip.toLowerCase(Locale.ROOT)+" app matches “"+appFilter+"”. Clear the search or pick another category.",13,MUT,false));
   if(!appFilter.isEmpty()){Button cb=btn("Clear search",true);
    cb.setOnClickListener(v->{appFilter="";buildKeepScroll();});ec.addView(cb);}
   return;}
  int shown=0;
  for(ApplicationInfo ai:shownList){
   if(++shown>60)break;
   String label=String.valueOf(getPackageManager().getApplicationLabel(ai));
   LinearLayout ac=card(null);
   String ver="?";try{ver=getPackageManager().getPackageInfo(ai.packageName,0).versionName;}catch(Exception e){}
   boolean isSys=(ai.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
   LinearLayout ah=new LinearLayout(this);ah.setOrientation(LinearLayout.HORIZONTAL);ah.setGravity(Gravity.CENTER_VERTICAL);
   ImageView aiv=new ImageView(this);try{aiv.setImageDrawable(ai.loadIcon(getPackageManager()));}catch(Exception e){}
   aiv.setBackground(glassBg(16));aiv.setPadding(dp(5),dp(5),dp(5),dp(5));
   ah.addView(aiv,new LinearLayout.LayoutParams(dp(46),dp(46)));
   LinearLayout at=new LinearLayout(this);at.setOrientation(LinearLayout.VERTICAL);at.setPadding(dp(12),0,0,0);
   TextView lt=tv(label,15,TEXT,true);lt.setMaxLines(1);
   lt.setEllipsize(android.text.TextUtils.TruncateAt.END);at.addView(lt);
   TextView pt=tv(ai.packageName,12,MUT,false);pt.setMaxLines(1);
   pt.setEllipsize(android.text.TextUtils.TruncateAt.END);at.addView(pt);
   int splits=ai.splitSourceDirs==null?0:ai.splitSourceDirs.length;
   at.addView(tv(ver+"  •  SDK "+ai.targetSdkVersion+"  •  "+fmtSize(new File(ai.sourceDir).length())
    +(splits>0?"  •  "+splits+" splits":""),12,MUT,false));
   ah.addView(at,new LinearLayout.LayoutParams(0,-2,1));
   TextView badge=tv(!ai.enabled?"Disabled":isSys?"System":"User",10,
    !ai.enabled?WARN:isSys?ACC:OK,true);
   badge.setBackground(glassBg(999));badge.setPadding(dp(9),dp(4),dp(9),dp(4));
   ah.addView(badge);ac.addView(ah);
   ac.setOnLongClickListener(v->{haptic(v);showAppSheet(ai,label);return true;});
   ac.setOnClickListener(v->showAppSheet(ai,label));
   LinearLayout r1=new LinearLayout(this);r1.setOrientation(LinearLayout.HORIZONTAL);
   r1.setPadding(0,dp(8),0,0);
   Button det=smallBtn("Details",false);det.setOnClickListener(v->showInstalledDetails(ai));r1.addView(det);
   Button ext=smallBtn("Extract",false);ext.setOnClickListener(v->extractApp(ai));r1.addView(ext);
   ac.addView(r1);
   LinearLayout r2=new LinearLayout(this);r2.setOrientation(LinearLayout.HORIZONTAL);
   Button info=smallBtn("App info",false);
   info.setOnClickListener(v->{try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+ai.packageName)));}catch(Exception e){setStatus(e.getMessage());}});r2.addView(info);
   Button un=smallBtn("Uninstall",false);un.setTextColor(PINK);
   un.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+ai.packageName)));}catch(Exception e){setStatus(e.getMessage());}});r2.addView(un);
   ac.addView(r2);}
 }
 void showInstalledDetails(ApplicationInfo ai){
  try{PackageInfo pi=getPackageManager().getPackageInfo(ai.packageName,pmFlags());
   Job j=new Job();j.label=String.valueOf(getPackageManager().getApplicationLabel(ai));
   j.pkg=ai.packageName;j.version=pi.versionName==null?"?":pi.versionName;
   j.versionCode=Build.VERSION.SDK_INT>=28?pi.getLongVersionCode():pi.versionCode;
   j.targetSdk=ai.targetSdkVersion;j.minSdk=ai.minSdkVersion;
   j.debuggable=(ai.flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0;
   j.testOnly=(ai.flags&ApplicationInfo.FLAG_TEST_ONLY)!=0;
   if(pi.requestedPermissions!=null)j.perms=pi.requestedPermissions;
   j.signerSha=signerDigest(pi);j.installedVersion=j.version;j.installedCode=j.versionCode;j.sigMatch=1;
   Part base=new Part();base.name="base.apk";base.file=new File(ai.sourceDir);base.size=base.file.length();
   j.parts.add(base);
   if(ai.splitSourceDirs!=null)for(String s:ai.splitSourceDirs){Part sp=new Part();
    sp.name=new File(s).getName();sp.file=new File(s);sp.size=sp.file.length();j.parts.add(sp);}
   for(Part part:j.parts)j.totalSize+=part.size;
   j.inspect=inspectZip(base.file)
    +"Installed: "+new Date(pi.firstInstallTime)+" • updated "+new Date(pi.lastUpdateTime)+"\n"
    +"Source: "+ai.sourceDir+"\n";
   try{j.sha=sha256File(base.file);}catch(Exception e){}
   scan(j);showDetails(j);
  }catch(Exception e){setStatus("Details failed: "+e.getMessage());}}
 String sha256File(File f)throws Exception{MessageDigest md=MessageDigest.getInstance("SHA-256");
  try(InputStream in=new FileInputStream(f)){byte[] b=new byte[65536];int n;
   while((n=in.read(b))>0)md.update(b,0,n);}
  StringBuilder sb=new StringBuilder();for(byte bb:md.digest())sb.append(String.format("%02x",bb));
  return sb.toString();}
 void extractApp(ApplicationInfo ai){setStatus("Extracting "+ai.packageName+"…");
  new Thread(()->{try{
   String label=String.valueOf(getPackageManager().getApplicationLabel(ai))
    .replaceAll("[^A-Za-z0-9._-]+","_");
   String ver="";try{ver=getPackageManager().getPackageInfo(ai.packageName,0).versionName;if(ver==null)ver="";}catch(Exception e){}
   ver=ver.replaceAll("[^A-Za-z0-9._-]+","_");
   List<File> files=new ArrayList<>();files.add(new File(ai.sourceDir));
   if(ai.splitSourceDirs!=null)for(String s:ai.splitSourceDirs)files.add(new File(s));
   boolean bundle=files.size()>1;
   String outName=label+"-"+ver+(bundle?".apks":".apk");
   OutputStream out;String where;
   if(Build.VERSION.SDK_INT>=29){
    ContentValues cv=new ContentValues();
    cv.put(MediaStore.Downloads.DISPLAY_NAME,outName);
    cv.put(MediaStore.Downloads.MIME_TYPE,bundle?"application/octet-stream":"application/vnd.android.package-archive");
    cv.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/SleekInstaller");
    Uri u=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,cv);
    if(u==null)throw new Exception("MediaStore refused");
    out=getContentResolver().openOutputStream(u);where="Downloads/SleekInstaller/"+outName;}
   else{File dir=new File(getExternalFilesDir(null),"extracts");dir.mkdirs();
    File f=new File(dir,outName);out=new FileOutputStream(f);where=f.getAbsolutePath();}
   byte[] buf=new byte[65536];
   try(OutputStream o=out){
    if(bundle){ZipOutputStream z=new ZipOutputStream(o);
     for(File f:files){z.putNextEntry(new ZipEntry(f.getName()));
      try(InputStream in=new FileInputStream(f)){int n;while((n=in.read(buf))>0)z.write(buf,0,n);}
      z.closeEntry();}
     z.finish();}
    else try(InputStream in=new FileInputStream(files.get(0))){int n;while((n=in.read(buf))>0)o.write(buf,0,n);}}
   recordHistory("Extracted "+ai.packageName+" → "+where);
   runOnUiThread(()->setStatus("Extracted to "+where));
  }catch(Exception e){runOnUiThread(()->setStatus("Extract failed: "+e.getMessage()));}}).start();}

 // ---------- Settings (sub-tabs) ----------
 void divider(LinearLayout c){View v=new View(this);v.setBackgroundColor(LINE);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Math.max(1,dp(1)));
  lp.setMargins(0,0,0,0);v.setLayoutParams(lp);c.addView(v);}
 void section(LinearLayout c,String title,String note){
  TextView h=tv(title.toUpperCase(Locale.ROOT),11,ACC,true);h.setLetterSpacing(0.14f);
  h.setPadding(0,dp(22),0,dp(6));c.addView(h);
  if(note!=null){TextView n=tv(note,12,MUT,false);n.setPadding(0,0,0,dp(8));c.addView(n);}}
 Switch toggle(LinearLayout c,String label,String key,boolean def,String note){
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
  row.setMinimumHeight(dp(66));row.setPadding(0,dp(10),0,dp(10));
  LinearLayout texts=new LinearLayout(this);texts.setOrientation(LinearLayout.VERTICAL);
  texts.addView(tv(label,15,TEXT,false));if(note!=null){TextView n=tv(note,12,MUT,false);n.setPadding(0,dp(3),dp(16),0);texts.addView(n);}
  row.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
  Switch sw=new Switch(this);
  int[][] states={{android.R.attr.state_checked},{}};
  sw.setThumbTintList(new android.content.res.ColorStateList(states,new int[]{0xFFFFFFFF,MUT}));
  sw.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{SLEEK?PINK:ACC,SLEEK?0xFF2A1650:0xFF2A2140}));
  sw.setChecked(p.getBoolean(key,def));sw.setShowText(false);
  sw.setOnCheckedChangeListener((v,chk)->{p.edit().putBoolean(key,chk).apply();haptic(v);
   if(key.equals("bar_labels")||key.equals("floating_bar")||key.equals("glass"))buildKeepScroll();});row.addView(sw);
  row.setOnClickListener(v->sw.setChecked(!sw.isChecked()));
  c.addView(row);divider(c);return sw;}
 ArrayAdapter<String> spinnerAdapter(String[] options){
  return new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,options){
   public View getView(int pos,View cv,ViewGroup parent){TextView t=(TextView)super.getView(pos,cv,parent);
    t.setTextColor(TEXT);return t;}
   public View getDropDownView(int pos,View cv,ViewGroup parent){TextView t=(TextView)super.getDropDownView(pos,cv,parent);
    t.setTextColor(TEXT);t.setBackgroundColor(CARD);t.setPadding(dp(16),dp(14),dp(16),dp(14));t.setTextSize(14);return t;}};}
 void choice(LinearLayout c,String label,String key,String[] options,String def){choice(c,label,key,options,def,null);}
 void choice(LinearLayout c,String label,String key,String[] options,String def,String note){
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
  row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(66));row.setPadding(0,dp(10),0,dp(10));
  LinearLayout texts=new LinearLayout(this);texts.setOrientation(LinearLayout.VERTICAL);
  texts.addView(tv(label,15,TEXT,false));
  if(note!=null){TextView n=tv(note,12,MUT,false);n.setPadding(0,dp(3),dp(16),0);texts.addView(n);}
  row.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
  String cur=p.getString(key,def);
  TextView val=tv(cur+"  ›",12,ACC,true);val.setGravity(Gravity.END);
  val.setSingleLine(false);val.setEllipsize(null);val.setMaxWidth(dp(170));
  val.setBackground(glassBg(10));val.setPadding(dp(10),dp(7),dp(10),dp(7));
  row.addView(val,new LinearLayout.LayoutParams(-2,-2));
  row.setOnClickListener(v->{haptic(v);
   String[] items=new String[options.length];
   for(int i=0;i<options.length;i++)items[i]=(options[i].equals(p.getString(key,def))?"●  ":"○  ")+options[i];
   showMenu(label,items,idx->{if(options[idx].equals(p.getString(key,def)))return;
    p.edit().putString(key,options[idx]).apply();
    if(key.equals("theme"))p.edit().putString("accent","Preset").apply();
    setStatus(label+": "+options[idx]);
    if(key.equals("theme")||key.equals("ui_style")||key.equals("accent")||key.equals("corners")||key.equals("density")||key.equals("font_scale")){applyTheme();buildKeepScroll();}
    else if(key.equals("app_sort")){appCache=null;buildKeepScroll();}
    else buildKeepScroll();});});
  c.addView(row);divider(c);}
 // searchable settings index: label | tab | keywords
 static final String[][] SET_INDEX={
  {"Install mode / authorizer","0","root shizuku dhizuku session privilege silent"},
  {"Default installer / stop system installer","0","default system installer disable keep restore packageinstaller always handler"},
  {"Presentation","0","dialog notification background ignore auto external request"},
  {"Auto-install after picking","0","auto silent confirm"},
  {"Confirm before install","0","popup sheet dialog"},
  {"Delete source after install","0","delete file cleanup"},
  {"Smart split selection","0","abi density language splits"},
  {"Per-app profiles","0","profile per app package"},
  {"Smart authorization fallback","0","root fallback session"},
  {"Require device authentication","0","biometric pin pattern lock"},
  {"Record operation history","0","history log records"},
  {"Install location","0","internal external storage"},
  {"Battery optimizations","0","battery background"},
  {"Allow downgrade","1","downgrade older version flag"},
  {"Grant all runtime permissions","1","grant permissions flag"},
  {"Bypass low target SDK block","1","target sdk old app flag"},
  {"Install for all users","1","user all flag"},
  {"Package verification","1","verification skip flag"},
  {"DexOpt after root install","1","dexopt compile speed"},
  {"Replace existing app","1","replace reinstall update flag"},
  {"Allow test-only apps","1","test only flag"},
  {"Don't kill running app","1","dont kill flag update"},
  {"Instant app","1","instant ephemeral flag"},
  {"Force queryable","1","queryable visibility flag"},
  {"Request update ownership","1","update ownership flag"},
  {"Install reason","1","reason user policy restore setup"},
  {"Package source","1","source store downloaded local"},
  {"Target user ID","1","user id secondary"},
  {"Installer package","1","installer package play vending record"},
  {"Theme presets","2","theme color dark sleek glass pink violet fox"},
  {"Corners","2","corners rounded soft round radius"},
  {"Density","2","density compact comfortable padding"},
  {"Font size","2","font size poppins text large small"},
  {"Glass surfaces","2","glass solid cards surfaces"},
  {"Haptics","2","haptics vibration touch feedback"},
  {"Bottom-bar labels","2","bar labels navigation icons"},
  {"Accent color","2","accent color pink violet"},
  {"UI style","2","material miuix glass style"},
  {"Floating bottom bar","2","bar navigation floating dock"},
  {"Colorful dialog","2","dialog sheet tint icon color"},
  {"Dialog options","2","dialog path initiator dismiss expand details differences long-press queue icon copy"},
  {"Install result notifications","2","notification result"},
  {"Smart suggestions","2","suggestions fixes sheet"},
  {"Offline safety scan","3","scan safety risk heuristic"},
  {"Block high-risk","3","block risk score"},
  {"Block signature mismatch","3","signature mismatch signer"},
  {"Block unknown signature","3","signature unknown signer unreadable"},
  {"Blacklist","3","blacklist block package"},
  {"Confirm before clearing queue","4","queue clear confirm"},
  {"Retry failed batch items once","4","queue batch retry failed"},
  {"Restore queue on launch","4","queue restore batch launch"},
  {"Long-press Install queues it","4","queue long-press install dialog"},
  {"Installer profiles","5","profile save restore named"},
  {"Backup & restore","5","backup export import json"},
  {"Reset all settings","5","reset defaults clear settings"}};
 // ---------- Default installer (v3.2) ----------
 // Research: Android has NO RoleManager "installer" role and no public API
 // to force a third-party APK handler default. Preferred-activity ("Always")
 // is user-chosen; clearing the rival's defaults re-prompts. The system
 // installer UI (com.google.android.packageinstaller on GMS,
 // com.android.packageinstaller on AOSP) can be stopped reversibly with
 // root: pm disable-user --user 0 <pkg> / pm enable --user 0 <pkg>
 // (+ pm install-existing if it was removed for the user). It is kept on
 // the system partition, never deleted. WARNING: that UI also shows
 // Session-install + uninstall confirmations, so Session mode breaks
 // while stopped; Root pm installs do not need it.
 static final String[] SYS_INSTALLERS={"com.google.android.packageinstaller","com.android.packageinstaller"};
 List<String> sysInstallerPkgs(){
  LinkedHashSet<String> out=new LinkedHashSet<>();
  for(String pkg:SYS_INSTALLERS)try{
   getPackageManager().getApplicationInfo(pkg,PackageManager.MATCH_DISABLED_COMPONENTS|PackageManager.MATCH_UNINSTALLED_PACKAGES);
   out.add(pkg);}catch(Exception e){}
  try{Intent probe=new Intent(Intent.ACTION_VIEW);
   probe.setDataAndType(Uri.parse("content://sleek/probe.apk"),"application/vnd.android.package-archive");
   for(ResolveInfo ri:getPackageManager().queryIntentActivities(probe,PackageManager.MATCH_DISABLED_COMPONENTS)){
    String pkg=ri.activityInfo.packageName;
    if(pkg.equals(getPackageName()))continue;
    if((ri.activityInfo.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0
      &&(pkg.contains("packageinstaller")||pkg.contains("package_installer")))out.add(pkg);}
  }catch(Exception e){}
  return new ArrayList<>(out);}
 String sysInstallerState(String pkg){
  try{ApplicationInfo ai=getPackageManager().getApplicationInfo(pkg,
    PackageManager.MATCH_DISABLED_COMPONENTS|PackageManager.MATCH_UNINSTALLED_PACKAGES);
   int st=getPackageManager().getApplicationEnabledSetting(pkg);
   if(!ai.enabled||st==PackageManager.COMPONENT_ENABLED_STATE_DISABLED
     ||st==PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
     ||st==PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED)return "stopped/disabled";
   return "enabled";
  }catch(Exception e){return "not found for this user";}}
 boolean sysInstallerDisabled(){
  List<String> pkgs=sysInstallerPkgs();if(pkgs.isEmpty())return false;
  for(String pkg:pkgs)if(sysInstallerState(pkg).equals("enabled"))return false;
  return true;}
 void confirmSheet(String title,String body,String action,Runnable onGo){
  Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
  LinearLayout sheet=new LinearLayout(this);sheet.setOrientation(LinearLayout.VERTICAL);
  sheet.setBackground(dialogBg(LINE));sheet.setPadding(dp(24),dp(20),dp(24),dp(20));
  sheet.addView(tv(title,17,TEXT,true));
  TextView b=tv(body,14,MUT,false);b.setPadding(0,dp(8),0,dp(8));sheet.addView(b);
  Button go=btn(action,true);go.setOnClickListener(v->{d.dismiss();onGo.run();});sheet.addView(go);
  Button no=btn("Cancel \u2014 change nothing",false);no.setOnClickListener(v->d.dismiss());sheet.addView(no);
  applyPoppins(sheet);d.setContentView(sheet);centerDialog(d,0.92f,0);
  d.show();}
 void sysInstallerRootAction(String mode){
  List<String> pkgs=sysInstallerPkgs();
  if(pkgs.isEmpty()&&!mode.equals("restore")){
   setStatus("No system installer found for this user \u2014 nothing to stop. Sleek is already the only handler Android can pick; open an APK and choose Sleek \u2192 Always if prompted.");
   recordHistory("Default installer: no system installer found, nothing stopped");return;}
  if(pkgs.isEmpty())pkgs=Arrays.asList(SYS_INSTALLERS);
  StringBuilder cmd=new StringBuilder();cmd.append("id; ");
  for(String pkg:pkgs){
   if(mode.equals("disable")){
    cmd.append("cmd package clear-preferred-activities --user 0 ").append(shellQuote(pkg)).append(" 2>&1; ");
    cmd.append("pm clear-preferred-activities ").append(shellQuote(pkg)).append(" 2>&1; ");
    cmd.append("pm disable-user --user 0 ").append(shellQuote(pkg)).append(" 2>&1; ");
   }else{
    cmd.append("pm install-existing --user 0 ").append(shellQuote(pkg)).append(" 2>&1; ");
    cmd.append("pm enable --user 0 ").append(shellQuote(pkg)).append(" 2>&1; ");
    for(String comp:sysHandlerComponents())if(comp.startsWith(pkg+"/"))
     cmd.append("pm enable --user 0 ").append(shellQuote(comp)).append(" 2>&1; ");
   }
   cmd.append("echo STATE ").append(pkg).append(" $(pm list packages -d --user 0 | grep -x ").append(shellQuote("package:"+pkg)).append(" || echo enabled); ");}
  setStatus((mode.equals("disable")?"Stopping":"Restoring")+" system installer via root\u2026 grant the su prompt if shown.");
  new Thread(()->{try{String out=runSu(cmd.toString());
    boolean rootOk=out.contains("uid=0");
    boolean nowDisabled=sysInstallerDisabled();
    boolean ok=rootOk&&(mode.equals("disable")?nowDisabled:!nowDisabled);
    runOnUiThread(()->{
     p.edit().putString("sys_installer_log",out.trim()).apply();
     if(ok&&mode.equals("disable")){
      p.edit().putString("sys_installer_mode","Disable system installer (root)")
       .putString("mode","Root (Magisk/KernelSU/APatch)").apply();
      setStatus("System installer stopped (kept, reversible). Authorizer switched to Root \u2014 Session confirmations need the system UI. Restore anytime below. Log: "+out.trim());
     }else if(ok){
      p.edit().putString("sys_installer_mode","Restore system").apply();
      setStatus("System installer restored/enabled. Pick Sleek \u2192 Always on next APK to keep Sleek default. Log: "+out.trim());
     }else setStatus("System installer "+mode+" did not verify (root="+(rootOk?"granted":"denied/unavailable")
       +", now "+(nowDisabled?"stopped":"enabled")+"). Nothing claimed. Output: "+out.trim());
     recordHistory("Default installer "+mode+" \u2014 "+(ok?"OK":"NOT VERIFIED")+": "+out.trim());
     build();});
   }catch(Exception e){runOnUiThread(()->{
     setStatus("System installer "+mode+" failed: "+e.getMessage());
     recordHistory("Default installer "+mode+" FAILED: "+e.getMessage());build();});}}).start();}

 String defaultHandlerPkg(){
  try{Intent probe=new Intent(Intent.ACTION_VIEW);
   probe.setDataAndType(Uri.parse("content://sleek/probe.apk"),"application/vnd.android.package-archive");
   ResolveInfo ri=getPackageManager().resolveActivity(probe,PackageManager.MATCH_DEFAULT_ONLY);
   if(ri==null||ri.activityInfo==null)return null;
   String pkg=ri.activityInfo.packageName;
   if(pkg.equals("android"))return null; // resolver = no default set
   return pkg;}catch(Exception e){return null;}}
 List<String> sysHandlerComponents(){
  LinkedHashSet<String> out=new LinkedHashSet<>();
  try{Intent probe=new Intent(Intent.ACTION_VIEW);
   probe.setDataAndType(Uri.parse("content://sleek/probe.apk"),"application/vnd.android.package-archive");
   for(ResolveInfo ri:getPackageManager().queryIntentActivities(probe,PackageManager.MATCH_DISABLED_COMPONENTS|PackageManager.MATCH_ALL)){
    String pkg=ri.activityInfo.packageName;
    if(pkg.equals(getPackageName())||pkg.equals("android"))continue;
    if((ri.activityInfo.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0)
     out.add(pkg+"/"+ri.activityInfo.name);}
  }catch(Exception e){}
  return new ArrayList<>(out);}
 void takeoverFlow(){
  List<String> comps=sysHandlerComponents();
  confirmSheet("Make Sleek the default?",
   "Root disables ONLY the system installer's APK-open screen ("+(comps.isEmpty()?"none found":String.join(", ",comps))+") and clears its Always default. "
   +"The system installer stays installed and its session/uninstall confirmations keep working. Restore in Settings \u2192 Default installer. "
   +"No root? Cancel and use Keep system \u2192 clear defaults \u2192 open an APK \u2192 Sleek \u2192 Always.",
   "Take over (root)",()->{
    StringBuilder cmd=new StringBuilder("id; ");
    for(String pkg:sysInstallerPkgs()){
     cmd.append("cmd package clear-preferred-activities --user 0 ").append(shellQuote(pkg)).append(" 2>&1; ");
     cmd.append("pm clear-preferred-activities ").append(shellQuote(pkg)).append(" 2>&1; ");}
    for(String comp:comps)cmd.append("pm disable --user 0 ").append(shellQuote(comp)).append(" 2>&1; ");
    setStatus("Taking over APK handling via root\u2026 grant the su prompt if shown.");
    new Thread(()->{try{String out=runSu(cmd.toString());
      boolean rootOk=out.contains("uid=0");
      String now=defaultHandlerPkg();
      boolean ok=rootOk&&(getPackageName().equals(now)||now==null);
      runOnUiThread(()->{
       if(ok){p.edit().putString("sys_installer_mode","Sleek default (handler takeover, root)").apply();
        setStatus("Done \u2014 APKs now open in Sleek"+(now==null?" (pick Sleek \u2192 Always once if asked)":"")+". Log: "+out.trim());}
       else setStatus("Takeover did not verify (root="+(rootOk?"granted":"denied/unavailable")+", default now="+(now==null?"chooser":now)+"). Use Keep system \u2192 Always flow in Settings. Output: "+out.trim());
       recordHistory("Default installer takeover \u2014 "+(ok?"OK":"NOT VERIFIED")+": "+out.trim());build();});
     }catch(Exception e){runOnUiThread(()->{setStatus("Takeover failed: "+e.getMessage());build();});}}).start();});}
 void defaultInstallerCard(){
  LinearLayout c=card("Default installer \u2014 Sleek first");
  section(c,"Stop, keep, or restore the system installer",
   "Android has no installer role/default API, so Sleek can't force itself default. Keep-system = choose Sleek \u2192 Always once. Stop-system = root disable-user (kept on device, reversible) so APKs fall to Sleek.");
  List<String> pkgs=sysInstallerPkgs();
  StringBuilder st=new StringBuilder();
  st.append("Mode: ").append(p.getString("sys_installer_mode","Keep system (Sleek via Always)"));
  st.append("\nAuthorizer: ").append(p.getString("mode","Session (system)"));
  if(pkgs.isEmpty())st.append("\nSystem installer: none found for this user (already gone/stopped \u2014 Sleek is the handler left).");
  for(String pkg:pkgs)st.append("\n\u2022 ").append(pkg).append(" \u2014 ").append(sysInstallerState(pkg));
  c.addView(tv(st.toString(),13,MUT,false));
  String defH=defaultHandlerPkg();
  c.addView(tv("APKs currently open in: "+(defH==null?"chooser (no default)":defH.equals(getPackageName())?"Sleek Installer \u2713":defH),13,TEXT,false));
  Button take=btn("Make Sleek default \u2014 takeover (root, handler only)",true);
  take.setOnClickListener(v->takeoverFlow());c.addView(take);
  Button keep=btn("Keep system \u2014 make Sleek default (Always)",false);
  keep.setOnClickListener(v->{
   p.edit().putString("sys_installer_mode","Keep system (Sleek via Always)").apply();
   recordHistory("Default installer: keep system, Sleek via Always");
   showMenu("Make Sleek the default",new String[]{
    "1. Clear system installer defaults (App info)",
    "2. Open default apps settings",
    "3. Allow install unknown apps (Sleek)",
    "Then open any APK \u2192 Sleek Installer \u2192 Always"},idx->{
    if(idx==0){List<String> ps=sysInstallerPkgs();
     if(ps.isEmpty())setStatus("No system installer to clear defaults for.");
     else try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+ps.get(0))));}
      catch(Exception e){setStatus(e.getMessage());}}
    else if(idx==1){try{startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));}
     catch(Exception e){try{startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(Exception e2){setStatus(e2.getMessage());}}}
    else if(idx==2){try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}
     catch(Exception e){setStatus(e.getMessage());}}
    else setStatus("Open an APK from Files/browser, pick Sleek Installer, tap Always. In App info use Open by default \u2192 Clear defaults first if Sleek isn't offered. No installer role exists to request.");});});
  c.addView(keep);
  Button stop=btn("Stop system installer (root, keep it, reversible)",true);
  stop.setOnClickListener(v->confirmSheet("Stop system installer?",
   "Root will run pm disable-user --user 0 on "+(pkgs.isEmpty()?"the system installer":String.join(", ",pkgs))
   +" and clear its preferred activities. It stays installed and Restore re-enables it.\n\n"
   +"Heads-up: its UI also confirms Session installs + uninstalls, so those break while stopped. "
   +"Sleek will switch Authorizer to Root (pm installs don't need that UI). "
   +"If root is denied, nothing is claimed changed.",
   "Stop it \u2014 use Sleek + Root",()->sysInstallerRootAction("disable")));
  c.addView(stop);
  Button restore=btn("Restore system installer (root)",false);
  restore.setOnClickListener(v->confirmSheet("Restore system installer?",
   "Root will pm install-existing (if removed for this user) + pm enable --user 0 on "
   +(pkgs.isEmpty()?String.join(", ",SYS_INSTALLERS):String.join(", ",pkgs))
   +". Session/uninstall confirmations come back. Sleek stays installed; re-pick Sleek \u2192 Always if Android asks again.",
   "Restore system installer",()->sysInstallerRootAction("restore")));
  c.addView(restore);
  c.addView(tv("Recovery if anything looks stuck: Restore above, or Termux/ADB: pm enable --user 0 com.google.android.packageinstaller (or com.android.packageinstaller). Every action is logged in History.",12,MUT,false));
 }
 void settingsTab(){
  LinearLayout sc=card(null);
  int profCount=0;for(String l:p.getString("profiles","").split("\n"))if(l.contains("|"))profCount++;
  sc.addView(eyebrow("Current setup"));
  sc.addView(tv(p.getString("mode","Session (system)"),17,TEXT,true));
  sc.addView(tv("Presentation: "+p.getString("presentation","Dialog")
   +"  •  Theme: "+p.getString("theme","Sleek")
   +"\n"+profCount+" profiles  •  Blacklist: "
   +(p.getString("blacklist","").trim().isEmpty()?"empty":p.getString("blacklist","").split(",").length+" packages")
   +"  •  Tap a value to change it",12,MUT,false));
  EditText setSearch=new EditText(this);setSearch.setBackground(glassBg(999));
  setSearch.setPadding(dp(16),dp(14),dp(16),dp(14));setSearch.setHint("Search settings…");
  setSearch.setText(p.getString("settings_query",""));setSearch.setTextColor(TEXT);setSearch.setHintTextColor(MUT);
  setSearch.setSingleLine(true);
  LinearLayout.LayoutParams qlp=new LinearLayout.LayoutParams(-1,-2);qlp.setMargins(0,dp(16),0,dp(8));
  setSearch.setLayoutParams(qlp);sc.addView(setSearch);
  LinearLayout results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);sc.addView(results);
  Runnable[] render={null};
  render[0]=()->{results.removeAllViews();
   String q=setSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
   p.edit().putString("settings_query",q).apply();
   if(q.isEmpty())return;int shown=0;
   for(String[] e:SET_INDEX){if(!(e[0].toLowerCase(Locale.ROOT).contains(q)||e[2].contains(q)))continue;
    if(++shown>8)break;final int dest=Integer.parseInt(e[1]);
    TextView r=tv("›  "+e[0]+"   ·   "+new String[]{"Authorizer","Install options","Appearance","Safety","Queue","Profiles"}[dest],14,TEXT,false);
    r.setPadding(dp(14),dp(13),dp(14),dp(13));r.setBackground(glassBg(14));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(8));r.setLayoutParams(lp);
    r.setOnClickListener(v->{subTab=dest;build();setStatus(e[0]+" — in "+new String[]{"Authorizer","Install options","Appearance","Safety","Queue","Profiles"}[dest]);});
    results.addView(r);}
   if(shown==0)results.addView(tv("No match — try root, theme, blacklist, profile.",12,MUT,false));};
  setSearch.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence a,int b,int c,int d){}
   public void onTextChanged(CharSequence a,int b,int c,int d){render[0].run();}
   public void afterTextChanged(android.text.Editable a){}});
  render[0].run();
  if(!p.getString("settings_query","").isEmpty()){
   Button clrS=btn("Clear search",false);
   clrS.setOnClickListener(v->{p.edit().putString("settings_query","").apply();buildKeepScroll();});
   sc.addView(clrS);}
  // Categories as a visible 2-column grid (v3.6.2): icon, name, what is
  // inside, and a real setting count — no hidden sideways scroll.
  LinearLayout catCard=card(null);
  catCard.addView(eyebrow("Categories"));
  String[] names={"Authorizer","Install options","Appearance","Safety","Queue","Profiles"};
  String[] catIcons={"◉","▣","◐","✓","▦","◎"};
  String[] catDesc={"Root, session, default installer","Flags and install metadata",
   "Theme, dialog, navigation","Scan, blocks, blacklist",
   "Batch installs and cleanup","Saved setups, backup, reset"};
  int[] catCounts=new int[6];
  for(String[] e:SET_INDEX)catCounts[Integer.parseInt(e[1])]++;
  LinearLayout[] catTiles=new LinearLayout[6];
  for(int i=0;i<6;i++){final int idx=i;
   catTiles[i]=categoryTile(catIcons[i],names[i],catDesc[i],
    catCounts[i]+" settings",subTab==i);
   catTiles[i].setOnClickListener(v->{haptic(v);subTab=idx;buildKeepScroll();});}
  categoryGrid(catCard,catTiles);
  catCard.addView(tv("Showing: "+names[subTab]+" — "+catDesc[subTab]+".",12,MUT,false));
  if(subTab==0){
   LinearLayout a=card("Authorizer & presentation");
   section(a,"Authorizer","Privilege backend for installs. Profile authorizer follows this unless overridden.");
   choice(a,"Install mode / authorizer","mode",
    new String[]{"Session (system)","Root (Magisk/KernelSU/APatch)","Shizuku (gated — API not bundled)"},"Session (system)","Session confirms each install; Root is silent; Shizuku is detected-only, never faked.");
   a.addView(tv("Root falls back to Session on failure. Shizuku is detected only in "+VER+" — never fakes a silent install.",12,MUT,false));
   section(a,"Install flow",null);
   toggle(a,"Auto-install after picking","auto_install",false,"Skips confirm popup; Session may still show the system dialog.");
   toggle(a,"Confirm before install","confirm_install",true,"Centered details dialog before installing.");
   toggle(a,"Delete source after install","delete_after",false,"Only on success, and only when the file provider allows deletion.");
   toggle(a,"Smart split selection","smart_splits",true,"Auto-unchecks wrong ABI / density / extra language splits.");
   toggle(a,"Per-app profiles","per_app_profiles",true,"Saved per-package options re-apply when that app is picked again.");
   section(a,"Presentation","How external install requests are handled (InstallerX profile modes).");
   choice(a,"Presentation (external install requests)","presentation",
    new String[]{"Dialog","Dialog auto-install","Background queue","Ignore requests"},"Dialog","Notification mode needs a foreground service Sleek does not fake.");
   a.addView(tv("Dialog: single centered dialog. Dialog auto: dialog opens and installs itself. Background: queue silently. Ignore: block the request (InstallerX profile modes; notification mode needs a foreground service Sleek doesn't fake).",12,MUT,false));
   section(a,"Authorization & records",null);
   toggle(a,"Smart authorization fallback","smart_auth",true,"Root fails → automatically fall back to system session. Off = fail hard.");
   toggle(a,"Require device authentication to install","biometric",false,"PIN/pattern/biometric confirm in the install dialog, when the device has a lock.");
   toggle(a,"Record operation history","history_enabled",true,"Up to 100 install/extract records.");
   Button batt=btn("Ignore battery optimizations",false);
   batt.setOnClickListener(v->{try{startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));
    }catch(Exception e){try{startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(Exception e2){setStatus(e2.getMessage());}}});
   a.addView(batt);
   choice(a,"Install location","location",new String[]{"Auto","Internal","External"},"Auto","Where Android places the app when it allows a choice.");
   LinearLayout auth=card("Authorizer status (explicit checks only)");
   auth.addView(tv("Nothing privileged runs in the background. Root is requested only when you tap below or install in Root mode.",13,MUT,false));
   TextView out=tv("Not checked yet.",14,MUT,false);auth.addView(out);
   Button root=btn("Check root (su -c id)",true);
   root.setOnClickListener(v->{out.setText("Requesting root…");
    new Thread(()->{try{String o=runSu("id");
      runOnUiThread(()->out.setText(o.contains("uid=0")?"Root granted: "+o.trim():"Root response: "+o.trim()));
     }catch(Exception e){runOnUiThread(()->out.setText("Root unavailable/denied: "+e.getMessage()));}}).start();});
   auth.addView(root);
   Button shiz=btn("Detect Shizuku",false);
   shiz.setOnClickListener(v->out.setText(shizukuInstalled()
    ?"Shizuku app installed. "+VER+" detects it but doesn't bundle the Shizuku API — silent Shizuku installs are gated; use Session or Root."
    :"Shizuku app not found. Install/start Shizuku, or use Session/Root mode."));auth.addView(shiz);
   Button dhiz=btn("About Dhizuku / device owner",false);
   dhiz.setOnClickListener(v->out.setText("Dhizuku needs device-owner setup on an account-free device. Not bundled in "+VER+" — honest gate, no fake toggle."));auth.addView(dhiz);
   defaultInstallerCard();
  }else if(subTab==1){
   LinearLayout b=card("Install options");
   section(b,"Privileged flags","Root mode only — Android ignores these in Session installs.");
   toggle(b,"Replace existing app (-r)","replace",true,"Reinstall/update over the existing copy.");
   toggle(b,"Allow downgrade (-d)","downgrade",false,"Root only; Session installs of older versions fail in Android.");
   toggle(b,"Allow test-only apps (-t)","allow_test",false,"Apps marked testOnly in their manifest.");
   toggle(b,"Grant all runtime permissions (-g)","grant_perms",false,"App never prompts for runtime permissions.");
   toggle(b,"Bypass low target SDK block","bypass_low_target",false,"Android 14+ root flag; ignored below 14.");
   toggle(b,"Install for all users (--user all)","all_users",false,"Every Android user/profile on the device.");
   toggle(b,"Package verification","verification",false,"Off (default, fast): Root skips the Play Protect scan wait (--skip-verification first try). On: verified first — can sit on Installing for a while, then auto-retries past a block.");
   toggle(b,"Don't kill running app (--dont-kill)","dont_kill",false,"Root flag; update without force-stopping first where ROM allows.");
   toggle(b,"Instant app (--instant)","instant_app",false,"Root flag; ephemeral install.");
   toggle(b,"Force queryable (--force-queryable)","force_queryable",false,"Root flag; other apps can see this package.");
   toggle(b,"Request update ownership","update_ownership",false,"Root flag / session where supported; future updates need your OK.");
   toggle(b,"DexOpt after root install","dexopt",false,"cmd package compile -m speed -f after a successful Root install.");
   section(b,"Install metadata","Recorded with the install; does not change who started it.");
   choice(b,"Install reason","install_reason",new String[]{"Unspecified","User","Policy","Device restore","Device setup"},"Unspecified");
   choice(b,"Package source (session)","package_source",new String[]{"Local file","Store","Downloaded file","Other","Unspecified"},"Local file");
   b.addView(tv("Target user ID (root --user, blank = current; ignored if All users is on):",13,MUT,false));
   EditText tu=new EditText(this);tu.setBackground(glassBg(20));tu.setPadding(dp(16),dp(14),dp(16),dp(14));
   tu.setText(p.getString("target_user",""));tu.setHint("0");tu.setTextColor(TEXT);tu.setHintTextColor(MUT);
   tu.setSingleLine(true);tu.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);b.addView(tu);
   Button saveTu=btn("Save target user",false);
   saveTu.setOnClickListener(v->{String v2=tu.getText().toString().trim();
    if(!v2.isEmpty()&&!v2.matches("[0-9]+")){setStatus("Target user must be a number.");return;}
    p.edit().putString("target_user",v2).apply();setStatus("Target user saved.");});b.addView(saveTu);
   Button adbVerify=btn("Disable ADB install verification (root)",false);
   adbVerify.setOnClickListener(v->new Thread(()->{try{
     String o=runSu("settings put global verifier_verify_adb_installs 0; settings get global verifier_verify_adb_installs");
     runOnUiThread(()->setStatus("ADB verify now: "+o.trim()+" (0 = disabled). Re-enable: settings put global verifier_verify_adb_installs 1"));
    }catch(Exception e){runOnUiThread(()->setStatus("ADB verify toggle failed: "+e.getMessage()));}}).start());
   b.addView(adbVerify);
   b.addView(tv("Installer package to record (root -i, blank = default). Note: this changes the recorded installer, not who started the install, and won't fool Play.",13,MUT,false));
   EditText ip=new EditText(this);ip.setBackground(glassBg(20));ip.setPadding(dp(16),dp(14),dp(16),dp(14));
   ip.setText(p.getString("installer_pkg",""));ip.setHint("com.android.vending");
   ip.setTextColor(TEXT);ip.setHintTextColor(MUT);ip.setSingleLine(true);b.addView(ip);
   LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
   String[][] presets={{"Default",""},{"Play","com.android.vending"},{"F-Droid","org.fdroid.fdroid"},{"Aurora","com.aurora.store"},{"Amazon","com.amazon.venezia"},{"Samsung","com.sec.android.app.samsungapps"},{"Xiaomi","com.xiaomi.market"},{"Huawei","com.huawei.appmarket"}};
   HorizontalScrollView hsv2=new HorizontalScrollView(this);hsv2.setHorizontalScrollBarEnabled(false);
   LinearLayout prow=new LinearLayout(this);prow.setOrientation(LinearLayout.HORIZONTAL);hsv2.addView(prow);
   for(String[] pr:presets){Button pb=smallBtn(pr[0],false);
    pb.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
    pb.setOnClickListener(v->{ip.setText(pr[1]);p.edit().putString("installer_pkg",pr[1]).apply();
     setStatus("Installer package: "+(pr[1].isEmpty()?"default":pr[1]));});prow.addView(pb);}
   b.addView(hsv2);
   Button saveIp=btn("Save installer package",false);
   saveIp.setOnClickListener(v->{String v2=ip.getText().toString().trim();
    if(!v2.isEmpty()&&!v2.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")){
     setStatus("That doesn't look like a package name — not saved.");return;}
    p.edit().putString("installer_pkg",v2).apply();setStatus("Installer package saved.");});b.addView(saveIp);
  }else if(subTab==2){
   LinearLayout c=card("Appearance");
   section(c,"Style","Sleek dark glass is the default theme. Changes apply instantly everywhere.");
   choice(c,"UI style","ui_style",new String[]{"Material","Miuix-like","Phantom Glass"},"Material");
   c.addView(tv("Theme presets",15,TEXT,true));
   c.addView(tv("Tap a theme to apply it everywhere instantly. The accent color resets to the theme preset.",12,MUT,false));
   for(int i=0;i<THEMES.length;i+=2){LinearLayout pr=new LinearLayout(this);pr.setOrientation(LinearLayout.HORIZONTAL);
    for(int k=i;k<Math.min(i+2,THEMES.length);k++){final String tn=THEMES[k];
     boolean cur=tn.equals(p.getString("theme","Sleek"));
     Button pb=smallBtn((cur?"● ":"")+tn,cur);pb.setTextSize(11);
     pb.setOnClickListener(v->{p.edit().putString("theme",tn).putString("accent","Preset").apply();applyTheme();buildKeepScroll();setStatus("theme: "+tn);});
     pr.addView(pb);}c.addView(pr);}
   choice(c,"Accent color","accent",new String[]{"Preset","Violet","Pink","Blue","Green","Orange","White"},"Preset");
   choice(c,"Corners","corners",new String[]{"Rounded","Soft","Extra round"},"Rounded");
   choice(c,"Density","density",new String[]{"Comfortable","Compact"},"Comfortable");
   choice(c,"Font size","font_scale",new String[]{"Normal","Small","Large"},"Normal");
   section(c,"Navigation & surfaces",null);
   toggle(c,"Floating bottom bar","floating_bar",true,"InstallerX-style pill bar; off docks it full-width.");
   toggle(c,"Bottom-bar labels","bar_labels",true,"Off shows icons only.");
   toggle(c,"Glass surfaces","glass",true,"Off = solid cards.");
   toggle(c,"Haptics","haptics",true,"Long-press, bar and settings taps.");
   LinearLayout d=card("Install dialog");
   section(d,"Dialog behaviour","The single centered dialog shown for each package.");
   toggle(d,"Colorful dialog","colorful_dialog",true,"Tint the dialog border from the app icon color.");
   toggle(d,"Show file path in dialog","dialog_path",true,null);
   toggle(d,"Show initiator in dialog","dialog_initiator",false,"Which app sent the package, when Android tells us.");
   toggle(d,"Dismissing dialog cancels","dismiss_cancels",true,"Off = dialog can't be tapped away mid-install.");
   toggle(d,"Tap icon copies details","icon_tap_copy",true,"Long-press icon always opens its menu.");
   toggle(d,"Install result notifications","notifications",true,"Success/failure notification after each install.");
   toggle(d,"Extended menu in dialog","extended_menu",true,"Options, details expander and per-app profile in the install dialog.");
   toggle(d,"Expand details by default","expand_details",false,"Temporary settings/details open when the dialog opens.");
   toggle(d,"Show only differences (updates)","diff_only",false,"Trim the metadata grid on updates to what changed.");
   toggle(d,"Smart suggestions","smart_suggestions",true,"Actionable fixes in the dialog: downgrade, signature, risk.");
  }else if(subTab==3){
   LinearLayout c=card("Safety");
   section(c,"Offline scan","Heuristic only — not antivirus, no uploads.");
   toggle(c,"Scan before install","scan",true,"Permission/flag/signature heuristic + SHA-256. Not antivirus, no uploads, no INTERNET permission.");
   toggle(c,"Block high-risk (score ≥ 70)","block_high_risk",false,"Enforced on every install path, popup included.");
   toggle(c,"Block signature mismatch","block_sig_mismatch",false,"Refuse updates signed by a different key than the installed copy.");
   toggle(c,"Block unknown signature","block_unknown_sig",false,"Refuse packages whose signer can't be read.");
   c.addView(tv("No VirusTotal/upload scanning — that needs network + your API key + per-file consent. Hashes are shown in Details so you can check them yourself.",13,MUT,false));
   LinearLayout b=card("Blacklist");
   section(b,"Blocked packages","Matched installs are refused on every path.");
   b.addView(tv("Package names to block (comma separated):",13,MUT,false));
   EditText bl=new EditText(this);bl.setBackground(glassBg(20));bl.setPadding(dp(16),dp(14),dp(16),dp(14));
   bl.setText(p.getString("blacklist",""));bl.setTextColor(TEXT);b.addView(bl);
   Button save=btn("Save blacklist",false);
   save.setOnClickListener(v->{p.edit().putString("blacklist",bl.getText().toString()).apply();
    setStatus("Blacklist saved.");});b.addView(save);
  }else if(subTab==4){
   LinearLayout q=card("Queue");
   section(q,"Batch behaviour","How the package queue runs and cleans up after itself.");
   q.addView(tv("Installed packages always leave the queue automatically; failures stay for retry.",13,MUT,false));
   toggle(q,"Confirm before clearing queue","queue_confirm_clear",true,"Ask before Clear queue deletes every queued package.");
   toggle(q,"Retry failed batch items once","queue_retry",false,"Batch install retries each failure one extra time.");
   toggle(q,"Restore queue on launch","restore_queue",true,"Re-analyzes picked files you granted access to.");
   toggle(q,"Long-press Install queues it","longpress_queue",true,"Queue instead of installing now, from the install dialog.");
   q.addView(tv("Queue now: "+queue.size()+" packages. Order is top to bottom — use ↑ ↓ on each queue card to reorder.",13,MUT,false));
   Button goQ=btn("Open queue",true);goQ.setOnClickListener(v->{tab=1;build();});q.addView(goQ);
  }else profilesTab();
 }
 String serializeOptions(){StringBuilder sb=new StringBuilder();
  for(String k:new String[]{"mode","location","installer_pkg"})
   sb.append(k).append("=").append(p.getString(k,"")).append(";");
  for(String k:new String[]{"replace","downgrade","allow_test","grant_perms","bypass_low_target",
      "all_users","verification","auto_install","delete_after","confirm_install"})
   sb.append(k).append("=").append(p.getBoolean(k,false)).append(";");
  return sb.toString();}
 void applyProfileString(String prof){SharedPreferences.Editor e=p.edit();
  for(String part:prof.split(";")){String[] kv=part.split("=",2);if(kv.length<2)continue;
   if(kv[1].equals("true")||kv[1].equals("false"))e.putBoolean(kv[0],Boolean.parseBoolean(kv[1]));
   else e.putString(kv[0],kv[1]);}
  e.apply();}
 void profilesTab(){
  LinearLayout d=card("Installer profiles");
  d.addView(tv("Save the current mode + flags as a named profile; restore in one tap. Per-app profiles (from the install popup) re-apply automatically.",13,MUT,false));
  EditText name=new EditText(this);name.setBackground(glassBg(20));name.setPadding(dp(16),dp(14),dp(16),dp(14));
  name.setHint("Profile name (e.g. Silent root)");name.setTextColor(TEXT);name.setHintTextColor(MUT);
  name.setSingleLine(true);d.addView(name);
  Button saveP=btn("Save current options as profile",true);
  saveP.setOnClickListener(v->{String n=name.getText().toString().trim().replaceAll("[|\\n]"," ");
   if(n.isEmpty()){setStatus("Give the profile a name first.");return;}
   String all=p.getString("profiles","");
   StringBuilder sb=new StringBuilder();
   for(String line:all.split("\n"))if(!line.startsWith(n+"|")&&!line.trim().isEmpty())sb.append(line).append("\n");
   sb.append(n).append("|").append(serializeOptions()).append("\n");
   p.edit().putString("profiles",sb.toString()).apply();setStatus("Profile saved: "+n);build();});
  d.addView(saveP);
  String all=p.getString("profiles","");
  if(all.trim().isEmpty())d.addView(tv("No profiles saved yet.",13,MUT,false));
  for(String line:all.split("\n")){if(line.trim().isEmpty())continue;
   String[] parts=line.split("\\|",2);if(parts.length<2)continue;
   LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
   row.setGravity(Gravity.CENTER_VERTICAL);
   row.addView(tv(parts[0],15,TEXT,false),new LinearLayout.LayoutParams(0,-2,1));
   Button load=smallBtn("Apply",true);
   load.setOnClickListener(v->{applyProfileString(parts[1]);setStatus("Profile applied: "+parts[0]);build();});
   row.addView(load);
   Button del=smallBtn("Delete",false);
   del.setOnClickListener(v->{StringBuilder sb=new StringBuilder();
    for(String l:p.getString("profiles","").split("\n"))
     if(!l.startsWith(parts[0]+"|")&&!l.trim().isEmpty())sb.append(l).append("\n");
    p.edit().putString("profiles",sb.toString()).apply();build();});
   row.addView(del);d.addView(row);}
  LinearLayout bk=card("Backup & restore");
  bk.addView(tv("Settings, profiles, blacklist and history to a JSON file you choose. Nothing leaves the device unless you share that file.",13,MUT,false));
  Button exp=btn("Export backup",false);
  exp.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
   i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/json");
   i.putExtra(Intent.EXTRA_TITLE,"sleek-installer-backup.json");
   try{startActivityForResult(i,11);}catch(Exception e){setStatus(e.getMessage());}});bk.addView(exp);
  Button reset=btn("Reset all settings to defaults",false);
  reset.setOnClickListener(v->new AlertDialog.Builder(this)
   .setTitle("Reset all settings?")
   .setMessage("Theme, authorizer, flags, profiles, blacklist and history return to defaults. Queued files stay.")
   .setPositiveButton("Reset",(d2,w2)->{String qu=p.getString("queue_uris","");
     p.edit().clear().putString("queue_uris",qu).apply();applyTheme();tab=3;subTab=0;build();
     setStatus("Settings reset to defaults.");})
   .setNegativeButton("Cancel",null).show());bk.addView(reset);
  Button imp=btn("Import backup",false);
  imp.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
   i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
   try{startActivityForResult(i,12);}catch(Exception e){setStatus(e.getMessage());}});bk.addView(imp);
  LinearLayout cr=card("Credits & inspiration");
  cr.addView(tv("Settings organization inspired by InstallerX Revived and Universal Installer (public feature lists). All code and art here are original; no assets copied. By Cali.",13,MUT,false));
 }
 void exportBackup(Uri uri){new Thread(()->{try{
   JSONObject o=new JSONObject();o.put("app","sleek-installer");o.put("version",VER);
   JSONObject vals=new JSONObject();
   for(Map.Entry<String,?> e:p.getAll().entrySet()){
    if(e.getKey().equals("queue_uris")||e.getKey().startsWith("pending_"))continue;
    vals.put(e.getKey(),e.getValue());}
   o.put("prefs",vals);
   try(OutputStream out=getContentResolver().openOutputStream(uri)){
    out.write(o.toString(2).getBytes("UTF-8"));}
   runOnUiThread(()->setStatus("Backup exported."));
  }catch(Exception e){runOnUiThread(()->setStatus("Export failed: "+e.getMessage()));}}).start();}
 void importBackup(Uri uri){new Thread(()->{try{
   String text=new String(readAll(getContentResolver().openInputStream(uri)),"UTF-8");
   JSONObject vals=new JSONObject(text).getJSONObject("prefs");
   SharedPreferences.Editor ed=p.edit();
   Iterator<String> keys=vals.keys();
   while(keys.hasNext()){String k=keys.next();Object v=vals.get(k);
    if(v instanceof Boolean)ed.putBoolean(k,(Boolean)v);
    else if(v instanceof String)ed.putString(k,(String)v);
    else if(v instanceof Number)ed.putLong(k,((Number)v).longValue());}
   ed.apply();
   runOnUiThread(()->{applyTheme();build();setStatus("Backup imported — settings restored.");});
  }catch(Exception e){runOnUiThread(()->setStatus("Import failed: "+e.getMessage()));}}).start();}

 // ---------- History ----------
 String historyCategory(String line){
  String l=line.toLowerCase(Locale.ROOT);
  if(l.contains("extract"))return "Extracted";
  if(l.contains("fail")||l.contains("blocked")||l.contains("error")
    ||l.contains("not verified")||l.contains("denied"))return "Failed";
  if(l.contains("install")||l.contains("update")||l.contains("downgrad")
    ||l.contains("reinstall")||l.contains(" ok"))return "Installed";
  return "Other";}
 void historyTab(){
  String h=p.getString("history","");
  List<String> lines=new ArrayList<>();
  for(String line:h.split("\n"))if(!line.trim().isEmpty())lines.add(line);
  String chip=p.getString("history_chip","All");
  LinearLayout c=card("Install history");
  c.addView(tv(lines.isEmpty()?"Nothing yet — installs, failures and extractions land here."
   :lines.size()+" records, newest first. Pick a category to filter.",13,MUT,false));
  String[] cats={"All","Installed","Failed","Extracted","Other"};
  String[] catIcons={"▤","✓","⚠","↓","◎"};
  String[] catDesc={"Every record","Installs and updates","Failures and blocks",
   "APK/APKS extractions","Takeover, profiles, misc"};
  LinearLayout[] tiles=new LinearLayout[cats.length];
  for(int i=0;i<cats.length;i++){final String cn=cats[i];int n=0;
   for(String line:lines)if(cn.equals("All")||historyCategory(line).equals(cn))n++;
   tiles[i]=categoryTile(catIcons[i],cn,catDesc[i],n+"",chip.equals(cn));
   tiles[i].setOnClickListener(v->{haptic(v);
    p.edit().putString("history_chip",cn).apply();buildKeepScroll();});}
  c.addView(eyebrow("Category"));
  categoryGrid(c,tiles);
  List<String> shownLines=new ArrayList<>();
  for(String line:lines)if(chip.equals("All")||historyCategory(line).equals(chip))shownLines.add(line);
  LinearLayout list=card(chip+"  •  "+shownLines.size());
  if(shownLines.isEmpty())list.addView(tv(lines.isEmpty()
   ?"No installs yet. Pick a package on Home to get started."
   :"Nothing in "+chip+" yet.",13,MUT,false));
  for(String line:shownLines){
   String cat=historyCategory(line);
   LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);
   r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(0,dp(8),0,dp(8));
   TextView dot=tv(cat.equals("Failed")?"⚠":cat.equals("Extracted")?"↓":"✓",13,
    cat.equals("Failed")?PINK:cat.equals("Extracted")?ACC:OK,true);
   dot.setBackground(glassBg(999));dot.setPadding(dp(8),dp(4),dp(8),dp(4));
   dot.setGravity(Gravity.CENTER);r.addView(dot);
   TextView t=tv(historyLine(line),13,TEXT,false);t.setPadding(dp(12),0,0,0);
   r.addView(t,new LinearLayout.LayoutParams(0,-2,1));
   r.setOnLongClickListener(v->{haptic(v);copyText("history entry",historyLine(line));return true;});
   list.addView(r);divider(list);}
  if(!lines.isEmpty()){LinearLayout row=new LinearLayout(this);
   row.setOrientation(LinearLayout.HORIZONTAL);
   Button cp=smallBtn("Copy history",false);cp.setOnClickListener(v->copyText("history",h));row.addView(cp);
   Button clear=smallBtn("Clear history",false);clear.setTextColor(PINK);
   clear.setOnClickListener(v->confirmSheet("Clear history?",
    "Remove all "+lines.size()+" history records? Installed apps and files are not touched.",
    "Clear history",()->{p.edit().remove("history").apply();build();setStatus("History cleared.");}));
   row.addView(clear);list.addView(row);}
  LinearLayout a=card("About");
  a.addView(tv("Sleek Installer "+VER+" • by Cali\nFormats: APK, APKS, APKM, XAPK, APK+, ZIP, OBB\n"
   +"Engines: PackageInstaller session, Root pm; Shizuku/Dhizuku detection gated (APIs not bundled)\n"
   +"Offline only — no INTERNET permission.\n"
   +"UI organization inspired by InstallerX Revived + Universal Installer; code and art original.",13,MUT,false));
 }

 String abiList(Job j){Set<String> out=new TreeSet<>();
  for(Part part:j.parts){String n=part.name.toLowerCase(Locale.ROOT);
   if(n.contains("arm64"))out.add("arm64-v8a");if(n.contains("armeabi"))out.add("armeabi-v7a");
   if(n.contains("x86_64"))out.add("x86_64");else if(n.contains("x86"))out.add("x86");}
  return out.isEmpty()?"universal":String.join(", ",out);}
 String langList(Job j){Set<String> out=new TreeSet<>();
  for(Part part:j.parts){String n=part.name.toLowerCase(Locale.ROOT);
   if(n.startsWith("split_config.")&&n.length()>13){String cfg=n.substring(13).replace(".apk","");
    if(cfg.length()==2)out.add(cfg);}}
  return out.isEmpty()?"—":String.join(", ",out);}
 int iconColor(Job j){try{if(j.icon==null)return ACC;
   Bitmap b=Bitmap.createBitmap(24,24,Bitmap.Config.ARGB_8888);
   Canvas cv=new Canvas(b);j.icon.setBounds(0,0,24,24);j.icon.draw(cv);
   long r=0,g=0,bl=0;int n=0;
   for(int y=0;y<24;y++)for(int x=0;x<24;x++){int px=b.getPixel(x,y);
    if(Color.alpha(px)>128){r+=Color.red(px);g+=Color.green(px);bl+=Color.blue(px);n++;}}
   if(n==0)return ACC;return Color.rgb((int)(r/n),(int)(g/n),(int)(bl/n));
  }catch(Exception e){return ACC;}}
 // ---------- Universal-style single centered install dialog ----------
 void showInstallPopup(Job j){showInstallPopup(j,false);}
 void showInstallPopup(Job j,boolean autoStart){
  // Single-sheet guard: same job already open / just dismissed = no second sheet.
  String key=jobKey(j);long now=System.currentTimeMillis();
  if(activeSheet!=null&&activeSheet.isShowing()){
   if(activeSheetJob==j||key.equals(jobKey(activeSheetJob)))return;
   if(sheetInstalling){setStatus("Finish the current install first.");toast("Finish the current install first");return;}
   try{activeSheet.dismiss();}catch(Exception ignored){}}
  // No silent debounce: a tap must always open the sheet or say why not.
  lastSheetKey=key;lastSheetAt=now;
  refreshInstalled(j);
  Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
  activeSheet=d;activeSheetJob=j;sheetInstalling=false;sheetSucceeded=false;
  d.setOnDismissListener(x->{if(activeSheet==d){activeSheet=null;activeSheetJob=null;
   sheetInstalling=false;sheetSucceeded=false;installPhase=null;biometricOk=false;
   sheetInstallBtn=null;sheetQueueBtn=null;sheetCancelBtn=null;
   sheetDoneBtn=null;sheetOpenBtn=null;sheetProg=null;sheetState=null;}});
  LinearLayout sheet=new LinearLayout(this);sheet.setOrientation(LinearLayout.VERTICAL);
  d.setCanceledOnTouchOutside(p.getBoolean("dismiss_cancels",true));
  d.setCancelable(p.getBoolean("dismiss_cancels",true));
  sheet.setBackground(dialogBg(p.getBoolean("colorful_dialog",true)?iconColor(j):ACC));
  sheet.setPadding(dp(20),dp(18),dp(20),dp(16));
  LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.HORIZONTAL);
  head.setGravity(Gravity.CENTER_VERTICAL);
  ImageView iv=new ImageView(this);
  if(j.icon!=null)iv.setImageDrawable(j.icon);else iv.setImageResource(android.R.drawable.sym_def_app_icon);
  iv.setBackground(glassBg(20));iv.setPadding(dp(8),dp(8),dp(8),dp(8));
  head.addView(iv,new LinearLayout.LayoutParams(dp(64),dp(64)));
  LinearLayout ht=new LinearLayout(this);ht.setOrientation(LinearLayout.VERTICAL);ht.setPadding(dp(12),0,0,0);
  TextView name=tv(j.label,19,TEXT,true);ht.addView(name);
  TextView meta=tv(j.pkg,12,MUT,false);ht.addView(meta);
  head.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  Button menuB=new Button(this);menuB.setText("⋮");menuB.setTextSize(20);menuB.setTextColor(TEXT);
  menuB.setBackground(glassBg(999));menuB.setMinimumWidth(0);menuB.setMinWidth(0);menuB.setPadding(0,0,0,0);
  menuB.setOnClickListener(v->showMenu(j.label,new String[]{
   "Copy package name","Copy SHA-256","Copy all details","Share details",
   "Save per-app profile","Add to blacklist","Details"},idx->{
   if(idx==0)copyText("package",j.pkg);else if(idx==1)copyText("SHA-256",j.sha);
   else if(idx==2)copyText("details",detailsText(j));
   else if(idx==3){Intent sh=new Intent(Intent.ACTION_SEND);sh.setType("text/plain");
    sh.putExtra(Intent.EXTRA_TEXT,detailsText(j));
    try{startActivity(Intent.createChooser(sh,"Share package details"));}catch(Exception e){toast(e.getMessage());}}
   else if(idx==4){p.edit().putString("profile_pkg_"+j.pkg,serializeOptions()).apply();toast("Per-app profile saved");}
   else if(idx==5){String bl=p.getString("blacklist","");
    if(!bl.contains(j.pkg))p.edit().putString("blacklist",bl.isEmpty()?j.pkg:bl+","+j.pkg).apply();
    toast("Blacklisted "+j.pkg);}
   else showDetails(j);}));
  head.addView(menuB,new LinearLayout.LayoutParams(dp(48),dp(48)));sheet.addView(head);
  String cmp=(kind(j)==3?"⚠ ":"✦ ")+kindLine(j);
  if(j.xposed)cmp+="  •  Xposed/LSPosed module";
  TextView cmpT=tv(cmp,14,kind(j)==3?WARN:kind(j)==1?OK:ACC,true);
  cmpT.setBackground(glassBg(16));cmpT.setPadding(dp(14),dp(11),dp(14),dp(11));
  LinearLayout.LayoutParams cmpLp=new LinearLayout.LayoutParams(-1,-2);
  cmpLp.setMargins(0,dp(12),0,dp(4));cmpT.setLayoutParams(cmpLp);sheet.addView(cmpT);
  if(kind(j)==1||kind(j)==2)
   sheet.addView(tv("Your data and settings stay.",12,MUT,false));
  else if(kind(j)==3&&!j.downgrade)
   sheet.addView(tv("Older version name, same version code — Android allows this, data stays.",12,MUT,false));
  iv.setOnClickListener(v->{if(p.getBoolean("icon_tap_copy",true))copyText("details",detailsText(j));});
  iv.setOnLongClickListener(v->{haptic(v);menuB.performClick();return true;});
  if(p.getBoolean("dialog_path",true)&&j.uri!=null&&!j.name.isEmpty()
     &&!j.name.equals(j.label))
   sheet.addView(tv(j.name,11,MUT,false));
  if(p.getBoolean("dialog_initiator",false)){
   String ref="";try{if(getReferrer()!=null)ref=getReferrer().toString();}catch(Exception e){}
   sheet.addView(tv("Initiator: "+(ref.isEmpty()?"not reported by Android":ref),11,MUT,false));}
  ScrollView sv=new ScrollView(this);sv.setFillViewport(true);
  LinearLayout mid=new LinearLayout(this);mid.setOrientation(LinearLayout.VERTICAL);mid.setPadding(0,dp(4),0,dp(8));sv.addView(mid);
  // metadata grid (Universal preview) — inside scroll, header stays compact
  int obbCount=0;for(Part part:j.parts)if(part.obb)obbCount++;
  boolean diffOnly=p.getBoolean("diff_only",false)&&j.installedCode>=0;
  String[][] metaGrid=diffOnly
   ?new String[][]{{"Version",j.version+" ("+VersionCompare.fmtCode(j.versionCode)+")"},
     {"Parts",j.parts.size()+(obbCount>0?" ("+obbCount+" OBB)":"")+" • "+abiList(j)}}
   :new String[][]{{"Version",j.version+" ("+VersionCompare.fmtCode(j.versionCode)+")"},
     {"Size",fmtSize(j.totalSize)},
     {"Minimum / target SDK",(j.minSdk>0?j.minSdk+"":"?")+" / "+(j.targetSdk>0?j.targetSdk+"":"?")},
     {"Parts",j.bundleKind+" • "+j.parts.size()+(obbCount>0?" ("+obbCount+" OBB)":"")+" • "+abiList(j)}};
  for(int rI=0;rI<metaGrid.length;rI+=2){
   LinearLayout rowM=new LinearLayout(this);rowM.setOrientation(LinearLayout.HORIZONTAL);
   for(int cI=rI;cI<Math.min(rI+2,metaGrid.length);cI++){
    LinearLayout cell=new LinearLayout(this);cell.setOrientation(LinearLayout.VERTICAL);
    cell.setBackground(glassBg(20));cell.setPadding(dp(14),dp(10),dp(14),dp(10));cell.setMinimumHeight(dp(56));
    cell.addView(tv(metaGrid[cI][0],10,MUT,true));
    TextView val=tv(metaGrid[cI][1],14,TEXT,true);val.setPadding(0,dp(2),0,0);cell.addView(val);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
    lp.setMargins(cI%2==0?0:dp(6),dp(6),cI%2==0?dp(6):0,dp(6));cell.setLayoutParams(lp);rowM.addView(cell);}
   mid.addView(rowM);}
  // safety score bar
  LinearLayout safe=new LinearLayout(this);safe.setOrientation(LinearLayout.VERTICAL);
  safe.setPadding(0,dp(8),0,0);
  safe.addView(tv("Safety score "+(100-j.risk)+"/100  •  risk "+j.risk+" — "+j.riskNotes,12,
   j.risk>50?PINK:j.risk>20?WARN:OK,true));
  ProgressBar spb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  spb.setMax(100);spb.setProgress(100-j.risk);
  spb.setProgressTintList(android.content.res.ColorStateList.valueOf(j.risk>50?PINK:j.risk>20?WARN:OK));
  safe.addView(spb);mid.addView(safe);
  // warning banner
  String warn=null;
  if(j.sigMatch==0)warn="⚠ Signed by a different key than the installed copy — Android will refuse this as an update. Uninstall the old copy first (its data is lost) if you trust this file.";
  else if(j.downgrade)warn="⚠ Downgrade: installed "+j.installedVersion+" is newer. Needs Root mode + Allow downgrade; Session installs will fail.";
  else if(j.risk>=70)warn="⚠ High offline risk score ("+j.risk+"/100): "+j.riskNotes;
  // Same-version / name-only changes are not warnings — the banner
  // and data note already said it once.
  if(warn!=null){TextView w=tv(warn,12,j.sigMatch==0||j.risk>=70?PINK:WARN,true);
   w.setBackground(glassBg(18));w.setPadding(dp(12),dp(9),dp(12),dp(9));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
   lp.setMargins(0,dp(8),0,dp(2));w.setLayoutParams(lp);mid.addView(w);}
  int danger=0;
  for(String perm:j.perms){String shortP=perm.replace("android.permission.","");
   if(shortP.matches(".*(CAMERA|RECORD_AUDIO|ACCESS_FINE_LOCATION|READ_CONTACTS|READ_SMS|SEND_SMS|READ_EXTERNAL|WRITE_EXTERNAL|MANAGE_EXTERNAL|SYSTEM_ALERT|REQUEST_INSTALL|BIND_ACCESSIBILITY|QUERY_ALL).*"))danger++;}
  mid.addView(tv("Permissions: "+j.perms.length
   +(danger>0?"  •  ⚠ "+danger+" sensitive — see Details":""),13,danger>0?WARN:MUT,danger>0));
  // splits with All / None / Smart
  LinearLayout splitHead=new LinearLayout(this);splitHead.setOrientation(LinearLayout.HORIZONTAL);
  splitHead.setGravity(Gravity.CENTER_VERTICAL);
  TextView splitTitle=tv("Split packages and parts",15,ACC,true);splitHead.addView(splitTitle,new LinearLayout.LayoutParams(0,-2,1));
  splitHead.setPadding(0,dp(14),0,dp(4));
  List<CheckBox> boxes=new ArrayList<>();
  String[] selBtns={"All","Base only","Smart"};
  for(String sb:selBtns){Button b=new Button(this);b.setText(sb);b.setAllCaps(false);b.setTextSize(11);
   b.setTextColor(TEXT);b.setBackground(pillBg(sb.equals("Smart")));b.setPadding(dp(12),0,dp(12),0);b.setMinimumWidth(0);b.setMinWidth(0);b.setMinHeight(dp(36));b.setMinimumHeight(dp(36));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(36));lp.setMargins(dp(4),0,0,0);
   b.setLayoutParams(lp);
   b.setOnClickListener(v->{for(Part part:j.parts)part.selected=!sb.equals("Base only")||part==basePart(j);
    if(sb.equals("Smart")){boolean was=p.getBoolean("smart_splits",true);
     p.edit().putBoolean("smart_splits",true).apply();smartSelect(j);
     p.edit().putBoolean("smart_splits",was).apply();}
    for(int i=0;i<boxes.size();i++)boxes.get(i).setChecked(j.parts.get(i).selected);});
   splitHead.addView(b);}
  if(j.parts.size()>1)mid.addView(splitHead);
  else{TextView single=tv("Single package  •  "+fmtSize(j.totalSize),13,MUT,false);
   single.setPadding(0,dp(12),0,dp(2));mid.addView(single);}
  Part sheetBase=basePart(j);
  for(Part part:j.parts){CheckBox cb=new CheckBox(this);
   boolean isBase=part==sheetBase;if(isBase)part.selected=true;
   cb.setText((part.obb?"OBB ":"")+part.name+" ("+fmtSize(part.size)+")"+(isBase?"  •  base, required":""));
   cb.setTextColor(TEXT);cb.setButtonTintList(android.content.res.ColorStateList.valueOf(ACC));
   cb.setTextSize(13);cb.setMinHeight(dp(44));cb.setPadding(0,dp(4),0,dp(4));cb.setSingleLine(false);cb.setEllipsize(null);
   cb.setChecked(part.selected);cb.setEnabled(!isBase);
   cb.setOnCheckedChangeListener((v,chk)->part.selected=chk);boxes.add(cb);
   if(j.parts.size()>1)mid.addView(cb);}
  if(p.getBoolean("smart_suggestions",true)){
   LinearLayout sug=new LinearLayout(this);sug.setOrientation(LinearLayout.HORIZONTAL);
   if(j.downgrade){Button sb=smallBtn("Enable downgrade + Root",true);
    sb.setOnClickListener(v->{p.edit().putBoolean("downgrade",true)
      .putString("mode","Root (Magisk/KernelSU/APatch)").apply();
     toast("Downgrade + Root enabled");setStatus("Smart suggestion applied: downgrade + Root.");});
    sug.addView(sb);}
   if(j.sigMatch==0){Button sb=smallBtn("Uninstall old copy",true);
    sb.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+j.pkg)));}
     catch(Exception e){setStatus(e.getMessage());}});sug.addView(sb);}
   if(j.risk>=70){Button sb=smallBtn("Review risk details",false);
    sb.setOnClickListener(v->showDetails(j));sug.addView(sb);}
   if(j.xposed){Button sb=smallBtn("Open LSPosed",false);
    sb.setOnClickListener(v->{Intent li=getPackageManager().getLaunchIntentForPackage("org.lsposed.manager");
     if(li!=null)startActivity(li);else toast("LSPosed manager not found");});sug.addView(sb);}
   if(sug.getChildCount()>0){mid.addView(tv("Smart suggestions",14,ACC,true));mid.addView(sug);}}
  Button attachObb=btn("Attach standalone expansion file (OBB)",false);
  attachObb.setOnClickListener(v->{pendingObbJob=j;
   Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);
   i.setType("*/*");try{startActivityForResult(i,13);}catch(Exception e){setStatus(e.getMessage());}});
  mid.addView(attachObb);
  TextView authTitle=tv("Authorizer",14,ACC,true);
  authTitle.setPadding(0,dp(16),0,dp(6));mid.addView(authTitle);
  String[] modes={"Session (system)","Root (Magisk/KernelSU/APatch)","Shizuku (gated — API not bundled)"};
  TextView authVal=tv(p.getString("mode",modes[0])+"  ›",14,TEXT,true);
  authVal.setBackground(glassBg(999));authVal.setPadding(dp(16),dp(13),dp(16),dp(13));
  authVal.setGravity(Gravity.CENTER_VERTICAL);
  authVal.setOnClickListener(v->{String[] items=new String[modes.length];
   for(int i=0;i<modes.length;i++)items[i]=(modes[i].equals(p.getString("mode",modes[0]))?"●  ":"○  ")+modes[i];
   showMenu("Authorizer",items,idx->{p.edit().putString("mode",modes[idx]).apply();
    authVal.setText(modes[idx]+"  ›");setStatus("Authorizer: "+modes[idx]);});});
  mid.addView(authVal);
  mid.addView(tv("Privileged options below need Root; Session asks Android to confirm.",11,MUT,false));
  boolean extended=p.getBoolean("extended_menu",true);
  if(extended){TextView optTitle=tv("Options (privileged ones need Root)",14,ACC,true);
   optTitle.setPadding(0,dp(16),0,dp(2));mid.addView(optTitle);}
  LinearLayout opts=new LinearLayout(this);opts.setOrientation(LinearLayout.VERTICAL);
  String[][] optDefs={{"Allow downgrade","downgrade"},{"Grant permissions","grant_perms"},{"Allow test-only app","allow_test"},{"Delete source file","delete_after"}};
  LinearLayout optRow=null;
  for(int oi=0;oi<optDefs.length;oi++){String[] o=optDefs[oi];
   if(oi%2==0){optRow=new LinearLayout(this);optRow.setOrientation(LinearLayout.HORIZONTAL);opts.addView(optRow);}
   ToggleButton tb=new ToggleButton(this);
   tb.setTextOn(o[0]);tb.setTextOff(o[0]);tb.setText(o[0]);tb.setTextSize(11);tb.setAllCaps(false);
   tb.setTextColor(TEXT);tb.setSingleLine(false);tb.setEllipsize(null);tb.setMinimumWidth(0);tb.setMinWidth(0);tb.setMinHeight(dp(44));tb.setPadding(dp(4),0,dp(4),0);tb.setChecked(p.getBoolean(o[1],false));
   tb.setBackground(tb.isChecked()?pillBg(true):glassBg(999));
   tb.setOnCheckedChangeListener((v,chk)->{p.edit().putBoolean(o[1],chk).apply();
    tb.setBackground(chk?pillBg(true):glassBg(999));});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
   lp.setMargins(dp(2),dp(4),dp(2),dp(4));tb.setLayoutParams(lp);optRow.addView(tb);}
  if(extended)mid.addView(opts);
  // details expander
  TextView details=tv("",12,MUT,false);details.setVisibility(View.GONE);details.setTextIsSelectable(true);
  Button detBtn=btn("Details — permissions, signature, inspector",false);
  detBtn.setOnClickListener(v->{boolean show=details.getVisibility()!=View.VISIBLE;
   if(show)details.setText(detailsText(j));
   details.setVisibility(show?View.VISIBLE:View.GONE);
   detBtn.setText(show?"Hide details":"Details — permissions, signature, inspector");});
  if(p.getBoolean("expand_details",false)){details.setText(detailsText(j));
   details.setVisibility(View.VISIBLE);detBtn.setText("Hide details");}
  if(extended){mid.addView(detBtn);mid.addView(details);}
  Button perApp=btn("Save these options for "+j.pkg,false);
  perApp.setOnClickListener(v->{p.edit().putString("profile_pkg_"+j.pkg,serializeOptions()).apply();
   toast("Per-app profile saved");setStatus("Per-app profile saved for "+j.pkg);});
  if(extended)mid.addView(perApp);
  if(j.sigMatch==0){Button un=btn("Uninstall installed copy first",false);
   un.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+j.pkg)));}
    catch(Exception e){setStatus(e.getMessage());}});mid.addView(un);}
  sheet.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  ProgressBar prog=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  prog.setProgressTintList(android.content.res.ColorStateList.valueOf(ACC));
  prog.setIndeterminate(true);prog.setVisibility(View.GONE);sheet.addView(prog);
  TextView phaseT=tv("",11,ACC,false);phaseT.setPadding(0,dp(10),0,dp(2));
  phaseT.setVisibility(View.GONE);sheet.addView(phaseT);
  TextView state=tv("",13,MUT,true);state.setTextIsSelectable(true);state.setOnLongClickListener(v->{copyText("install result",state.getText().toString());return true;});
  sheet.addView(state);
  Button openBtn=btn("Open "+j.label,true);openBtn.setVisibility(View.GONE);
  openBtn.setOnClickListener(v->{Intent li=getPackageManager().getLaunchIntentForPackage(j.pkg);
   if(li!=null)startActivity(li);else toast("No launchable activity");});
  sheet.addView(openBtn);
  Button doneBtn=btn("Done",false);doneBtn.setVisibility(View.GONE);
  doneBtn.setOnClickListener(v->d.dismiss());sheet.addView(doneBtn);
  installPhase=t->{phaseT.setVisibility(View.VISIBLE);phaseT.setText(t);};
  LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.HORIZONTAL);
  actions.setPadding(0,dp(16),0,0);
  Button cancel=new Button(this);cancel.setText("Cancel");cancel.setAllCaps(false);
  cancel.setTextColor(TEXT);cancel.setBackground(pillBg(false));
  Button queueB=new Button(this);queueB.setText("Queue");queueB.setAllCaps(false);
  queueB.setTextColor(TEXT);queueB.setBackground(pillBg(false));
  Button install=new Button(this);install.setText(verb(j));install.setAllCaps(false);
  install.setTextColor(TEXT);install.setBackground(pillBg(true));
  cancel.setBackground(pillState(false));queueB.setBackground(pillState(false));
  install.setBackground(pillState(true));
  cancel.setTextColor(btnTextState(false));queueB.setTextColor(btnTextState(false));
  install.setTextColor(btnTextState(true));
  sheetInstallBtn=install;sheetQueueBtn=queueB;sheetCancelBtn=cancel;
  sheetDoneBtn=doneBtn;sheetOpenBtn=openBtn;sheetProg=prog;sheetState=state;
  if(j.sigMatch==0)install.setText(verb(j)+" (uninstall old first)");
  for(Button b:new Button[]{cancel,queueB,install}){b.setTypeface(poppins(true));b.setTextSize(15);b.setElevation(0);
   b.setMinimumWidth(0);b.setMinWidth(0);b.setPadding(dp(6),0,dp(6),0);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(56),1);
   lp.setMargins(dp(4),0,dp(4),0);b.setLayoutParams(lp);actions.addView(b);}
  sheet.addView(actions);
  cancel.setOnClickListener(v->d.dismiss());
  queueB.setOnClickListener(v->{if(queueFind(j.uri,j.sha)==null){queue.add(j);saveQueueUris();}
   setStatus("queued: "+j.label);d.dismiss();tab=1;build();});
  install.setOnLongClickListener(v->{haptic(v);
   if(!p.getBoolean("longpress_queue",true))return false;
   if(queueFind(j.uri,j.sha)==null){queue.add(j);saveQueueUris();}
   setStatus("queued: "+j.label);toast("queued "+j.label);d.dismiss();return true;});
  install.setOnClickListener(v->{
   if(sheetSucceeded){Intent li=getPackageManager().getLaunchIntentForPackage(j.pkg);
    if(li!=null)startActivity(li);else toast("No launchable activity");return;}
   if(sheetInstalling)return;
   List<Part> sel0=selectedApks(j);
   String err0=validate(j,sel0);
   if(err0!=null){state.setText(err0);setStatus(err0);
    finishJob(j,false,"✗ Can't install "+j.label+": "+err0);return;}
   if(preflightGuidance(j)){state.setText(
     "Not done yet — follow the guidance above, then tap "+verb(j)+" again.");return;}
   if(p.getBoolean("biometric",false)&&!biometricOk){
    android.app.KeyguardManager km=(android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE);
    if(km!=null&&km.isDeviceSecure()){
     Intent ci=km.createConfirmDeviceCredentialIntent("Confirm install","Authenticate to install "+j.label);
     if(ci!=null){try{startActivityForResult(ci,21);state.setText("Authenticate, then tap Install again.");return;}
      catch(Exception e){}}}
    biometricOk=true;}
   List<Part> sel=sel0;
   sheetInstalling=true;
   install.setEnabled(false);queueB.setEnabled(false);cancel.setText("Close");
   prog.setVisibility(View.VISIBLE);prog.setIndeterminate(true);
   phase(verbIng(j).toLowerCase(Locale.ROOT)+" "+j.label+"…");state.setText(verbIng(j)+" "+j.label+"…");
   doInstall(j,sel,state,prog,openBtn);});
  applyPoppins(sheet);d.setContentView(sheet);centerDialog(d,0.94f,j.parts.size()>1?0.88f:0.80f);
  d.show();
  if(autoStart)handler.postDelayed(()->{if(d.isShowing())install.performClick();},250);
 }
 // ---------- ROM / system update (v3.5.2) ----------
 // Opening a Resurrection Remix (or other) ROM zip lands here, never in
 // the APK queue. Routes, honestly labeled:
 //  - A/B payload zip: stage the zip to /data/ota_package (the directory
 //    update_engine is allowed to read) and drive update_engine_client
 //    --update --follow with the payload offset/size inside the zip and
 //    the payload_properties headers. Writes the INACTIVE slot only;
 //    reboot is a separate confirmed step, never automatic. This is the
 //    same engine recovery sideload uses; proven mechanism, but not yet
 //    proven on Cali's exact RR build — the log shows everything.
 //  - Recovery zip: stage to Download/SleekROM, write an
 //    OpenRecoveryScript if TWRP is detected, then confirmed reboot to
 //    recovery with exact tap instructions. Best-effort: RR/Lineage
 //    recovery has no script API Sleek can drive, so the final pick in
 //    recovery is manual. Payload route is preferred when available.
 //  - Fastboot image zip: no direct route from inside Android; Sleek
 //    stages the file and says so instead of faking a flash.
 static class RomUi{
  Dialog d;TextView log,state;ScrollView logSv;ProgressBar prog;
  Button primary,secondary,probeBtn,cancelBtn,closeBtn,rebootBtn,magiskBtn,deleteBtn;
  List<CheckBox> acks=new ArrayList<>();
  String hardBlock=null;boolean secondaryBlock=false;
  boolean flashing=false,finishedOk=false;
  boolean ueKnown=false,uePresent=false,twrp=false;String uePath="update_engine_client";
  StringBuilder logBuf=new StringBuilder();
 }
 RomUi romUi=null; java.lang.Process romProcess=null;
 String slotSuffix(){
  try{Class<?> sp=Class.forName("android.os.SystemProperties");
   String v=(String)sp.getMethod("get",String.class)
    .invoke(null,"ro.boot.slot_suffix");
   if(v!=null)return v.replace("_","").trim();}catch(Exception ignored){}
  return "";}
 int[] batteryState(){ // {percent, charging 1/0}
  try{Intent i=registerReceiver(null,
    new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
   if(i!=null){int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
    int scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);
    int st=i.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
    boolean charging=st==BatteryManager.BATTERY_STATUS_CHARGING
     ||st==BatteryManager.BATTERY_STATUS_FULL;
    if(level>=0&&scale>0)return new int[]{level*100/scale,charging?1:0};}
  }catch(Exception ignored){}
  return new int[]{-1,0};}
 long freeDataBytes(){
  try{return new android.os.StatFs(
   Environment.getDataDirectory().getPath()).getAvailableBytes();}
  catch(Exception e){return -1;}}
 String fmtDate(long epochSec){
  if(epochSec<=0)return "unknown";
  return new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US)
   .format(new Date(epochSec*1000L));}
 boolean magiskAppInstalled(){
  try{getPackageManager().getPackageInfo("com.topjohnwu.magisk",0);
   return true;}catch(Exception e){return false;}}
 void romLog(RomUi ui,String line){
  runOnUiThread(()->{ui.logBuf.append(line).append("\n");
   if(ui.log!=null){ui.log.setText(ui.logBuf.toString());
    if(ui.logSv!=null)ui.logSv.post(
     ()->ui.logSv.fullScroll(View.FOCUS_DOWN));}});}
 // Streaming root command for update_engine --follow (can run 10-30
 // min; runSu's 180s timeout must never kill it mid-write).
 int runSuStream(String cmd,java.util.function.Consumer<String> onLine)
     throws Exception{
  ProcessBuilder pb=new ProcessBuilder(suCmd(),"-c",cmd);
  pb.redirectErrorStream(true);
  java.lang.Process pr=pb.start();romProcess=pr;
  try(BufferedReader br=new BufferedReader(
      new InputStreamReader(pr.getInputStream(),"UTF-8"))){
   String line;while((line=br.readLine())!=null)onLine.accept(line);}
  int rc=pr.waitFor();romProcess=null;return rc;}

 void showRomSheet(Job j){
  RomUpdate.Info rom=j.rom;
  if(activeSheet!=null&&activeSheet.isShowing()){
   if(sheetInstalling||(romUi!=null&&romUi.flashing)){
    toast("Finish the current install/update first.");return;}
   try{activeSheet.dismiss();}catch(Exception ignored){}}
  Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
  RomUi ui=new RomUi();ui.d=d;romUi=ui;
  activeSheet=d;activeSheetJob=j;sheetInstalling=false;
  d.setOnDismissListener(x->{if(romUi==ui)romUi=null;
   if(activeSheet==d){activeSheet=null;activeSheetJob=null;}
   if(!ui.flashing)deleteJobCache(j);}); // big cache copy goes away
  LinearLayout sheet=new LinearLayout(this);
  sheet.setOrientation(LinearLayout.VERTICAL);
  sheet.setBackground(dialogBg(ACC));
  sheet.setPadding(dp(24),dp(20),dp(24),dp(20));
  sheet.addView(eyebrow("✦ SYSTEM UPDATE • "+VER));
  sheet.addView(tv((rom.romName.isEmpty()?"ROM zip":rom.romName)
   +" — update this phone",20,TEXT,true));
  sheet.addView(tv(j.name,12,MUT,false));

  String curDevice=Build.DEVICE,curProduct=Build.PRODUCT;
  int devVerdict=RomUpdate.deviceVerdict(rom,curDevice,curProduct);
  int age=RomUpdate.ageVerdict(rom,Build.TIME/1000L,Build.FINGERPRINT);
  String slot=slotSuffix();
  String newBuild=!rom.display.isEmpty()?rom.display
   :!rom.fingerprint.isEmpty()?rom.fingerprint:j.version;
  // Verdict banner: device + age in one place.
  String banner;int bannerCol;
  if(devVerdict==RomUpdate.DEV_MISMATCH){
   banner="⛔ Wrong device — this zip is for "
    +String.join(", ",rom.devices)+", this phone is "+curDevice
    +". Blocked unless you tick the advanced override below.";
   bannerCol=PINK;}
  else if(devVerdict==RomUpdate.DEV_UNKNOWN){
   banner="⚠ Device not stated in this zip — Sleek cannot verify it "
    +"is for "+curDevice+". Tick the acknowledgement below only if "
    +"you are sure.";
   bannerCol=WARN;}
  else{
   banner="✦ Device match: "+curDevice
    +(slot.isEmpty()?"":" • running slot "+slot.toUpperCase(Locale.ROOT)
      +", update writes the other slot");
   bannerCol=OK;}
  TextView bannerT=tv(banner,14,bannerCol,true);
  bannerT.setBackground(glassBg(16));
  bannerT.setPadding(dp(14),dp(11),dp(14),dp(11));
  LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(-1,-2);
  blp.setMargins(0,dp(12),0,dp(4));bannerT.setLayoutParams(blp);
  sheet.addView(bannerT);
  String ageLine;
  if(age==RomUpdate.AGE_NEWER)ageLine="Newer build than the running system.";
  else if(age==RomUpdate.AGE_OLDER)
   ageLine="⚠ Older build than the running system — downgrading a ROM "
    +"usually needs a clean flash; update_engine may refuse it by timestamp.";
  else if(age==RomUpdate.AGE_SAME)
   ageLine="Same build as the running system (re-flash).";
  else ageLine="Build date not readable in the zip — newer/older unknown.";
  sheet.addView(tv(ageLine,13,age==RomUpdate.AGE_OLDER?WARN:MUT,
   age==RomUpdate.AGE_OLDER));

  ScrollView sv=new ScrollView(this);sv.setFillViewport(true);
  LinearLayout mid=new LinearLayout(this);
  mid.setOrientation(LinearLayout.VERTICAL);
  mid.setPadding(0,dp(4),0,dp(8));sv.addView(mid);
  String[][] grid={
   {"Zip type",RomUpdate.kindLabel(rom.kind)},
   {"Size",fmtSize(j.totalSize)},
   {"New build",newBuild},
   {"Android",rom.android.isEmpty()?"unknown":rom.android
     +(rom.securityPatch.isEmpty()?"":" • patch "+rom.securityPatch)},
   {"Build date",fmtDate(rom.buildDateEpoch)
     +(rom.buildDateText.isEmpty()?"":" ("+rom.buildDateText+")")},
   {"For device",rom.devices.isEmpty()?"not stated"
     :String.join(", ",rom.devices)},
   {"Current build",Build.DISPLAY},
   {"Current Android",Build.VERSION.RELEASE+" • "+curDevice
     +(slot.isEmpty()?"":" • slot "+slot.toUpperCase(Locale.ROOT))},
   {"Current fingerprint",Build.FINGERPRINT},
   {"New fingerprint",rom.fingerprint.isEmpty()?"not stated":rom.fingerprint},
   {"SHA-256",j.sha}};
  for(int i=0;i<grid.length;i++){
   LinearLayout cell=new LinearLayout(this);
   cell.setOrientation(LinearLayout.VERTICAL);
   cell.setBackground(glassBg(20));
   cell.setPadding(dp(14),dp(12),dp(14),dp(12));
   cell.setMinimumHeight(dp(56));
   cell.addView(tv(grid[i][0],10,MUT,true));
   TextView val=tv(grid[i][1],14,TEXT,true);
   val.setPadding(0,dp(2),0,0);val.setTextIsSelectable(true);
   cell.addView(val);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
   lp.setMargins(0,dp(4),0,dp(4));cell.setLayoutParams(lp);
   mid.addView(cell);}
  for(String note:rom.notes)
   mid.addView(tv("⚠ "+note,13,WARN,true));
  if(rom.incrementalOta&&!rom.preBuild.isEmpty()
     &&!rom.preBuild.equals(Build.FINGERPRINT)){
   ui.hardBlock="Incremental OTA for a different pre-build — it "
    +"cannot apply over "+Build.DISPLAY+". Download the full zip instead.";
   ui.secondaryBlock=true; // recovery cannot apply it either
   mid.addView(tv("⛔ "+ui.hardBlock,13,PINK,true));}
  if(rom.kind==RomUpdate.PAYLOAD_AB
     &&!RomUpdate.payloadHeadersOk(rom.payloadProps)){
   ui.hardBlock="payload_properties.txt is missing/incomplete, so "
    +"the direct A/B route cannot run. Stage it for recovery instead.";
   mid.addView(tv("⛔ "+ui.hardBlock,13,PINK,true));}
  if(rom.kind==RomUpdate.FASTBOOT)
   mid.addView(tv("This is a fastboot image zip. Sleek cannot flash "
    +"partition images from inside Android — that needs fastboot from "
    +"another phone/PC. Sleek can stage the zip to Download for that.",
    13,WARN,true));

  // Pre-flight checklist
  TextView preTitle=tv("Pre-flight — all required",15,ACC,true);
  preTitle.setPadding(0,dp(14),0,dp(4));mid.addView(preTitle);
  int[] batt=batteryState();
  boolean battOk=batt[0]>=30;
  TextView battT=tv((battOk?"✓ ":"⛔ ")+"Battery "
   +(batt[0]<0?"unknown":batt[0]+"%")
   +(batt[1]==1?" (charging)":"")
   +(battOk?" — at least 30% required, satisfied."
     :" — charge to at least 30% before updating."),
   13,battOk?OK:PINK,true);
  mid.addView(battT);
  long free=freeDataBytes();
  boolean spaceOk=free<0||free>j.totalSize+300L*1024*1024;
  mid.addView(tv((spaceOk?"✓ ":"⛔ ")+"Free space "
   +(free<0?"unknown":fmtSize(free))+" — staging needs about "
   +fmtSize(j.totalSize)+" plus headroom.",
   13,spaceOk?OK:PINK,true));
  java.util.function.BiConsumer<String,Boolean> ack=(label,req)->{
   CheckBox cb=new CheckBox(this);cb.setText(label);
   cb.setTextColor(TEXT);cb.setTextSize(13);cb.setMinHeight(dp(48));
   cb.setSingleLine(false);cb.setEllipsize(null);
   cb.setButtonTintList(
    android.content.res.ColorStateList.valueOf(ACC));
   cb.setOnCheckedChangeListener((v,chk)->updateRomGate(j,ui));
   mid.addView(cb);if(req)ui.acks.add(cb);};
  ack.accept("I backed up what matters. A dirty update keeps data, "
   +"but a failed flash or a needed clean flash can still cost it.",true);
  ack.accept("Root/Magisk will be removed by the update. To keep it, "
   +"after the update finishes and BEFORE rebooting, open Magisk → "
   +"Install → Install to Inactive Slot (after OTA). Sleek never "
   +"flashes modules silently.",true);
  if(rom.vanillaHint||!rom.gappsHint)
   ack.accept("Google apps: this zip "
    +(rom.vanillaHint?"says vanilla/no-GApps":"shows no GApps inside")
    +" — if your current build has them and this one does not, "
    +"Google apps may break until flashed separately.",true);
  if(age==RomUpdate.AGE_OLDER)
   ack.accept("This build is OLDER than the running system and I "
    +"still want to try it (clean flash may be required).",true);
  if(devVerdict==RomUpdate.DEV_UNKNOWN)
   ack.accept("The zip does not state its device and I verified "
    +"myself that it is built for "+curDevice+".",true);
  if(devVerdict==RomUpdate.DEV_MISMATCH)
   ack.accept("ADVANCED OVERRIDE: this zip asserts "
    +String.join(", ",rom.devices)+" but this phone is "+curDevice
    +". I understand flashing it can brick the phone and recovery/"
    +"update_engine will probably refuse it anyway.",true);
  mid.addView(tv("Keep the old ROM zip and your current boot/init_boot "
   +"images somewhere safe — the other slot is the rollback until the "
   +"new build boots cleanly, and it stops being one after the next "
   +"update.",12,MUT,false));

  // Log viewer
  TextView logTitle=tv("Log",15,ACC,true);
  logTitle.setPadding(0,dp(14),0,dp(4));mid.addView(logTitle);
  ui.log=tv("Nothing run yet. A read-only root probe runs first "
   +"(slot, update_engine_client, TWRP, Magisk) — grant the su prompt.",
   11,MUT,false);
  ui.log.setTextIsSelectable(true);
  ui.log.setTypeface(Typeface.MONOSPACE);
  ui.logSv=new ScrollView(this);ui.logSv.setBackground(glassBg(16));
  ui.logSv.setPadding(dp(12),dp(10),dp(12),dp(10));
  ui.logSv.addView(ui.log);
  mid.addView(ui.logSv,new LinearLayout.LayoutParams(-1,dp(180)));
  LinearLayout logRow=new LinearLayout(this);
  logRow.setOrientation(LinearLayout.HORIZONTAL);
  Button copyLog=smallBtn("Copy log",false);
  copyLog.setOnClickListener(v->copyText("ROM update log",
   ui.logBuf.length()>0?ui.logBuf.toString():ui.log.getText().toString()));
  logRow.addView(copyLog);
  ui.probeBtn=smallBtn("Probe again (root, read-only)",false);
  ui.probeBtn.setOnClickListener(v->romProbe(j,ui));
  logRow.addView(ui.probeBtn);
  mid.addView(logRow);
  sheet.addView(sv,new LinearLayout.LayoutParams(-1,0,1));

  ui.prog=new ProgressBar(this,null,
   android.R.attr.progressBarStyleHorizontal);
  ui.prog.setProgressTintList(
   android.content.res.ColorStateList.valueOf(ACC));
  ui.prog.setIndeterminate(true);ui.prog.setVisibility(View.GONE);
  sheet.addView(ui.prog);
  ui.state=tv("",13,MUT,true);ui.state.setTextIsSelectable(true);
  sheet.addView(ui.state);

  ui.magiskBtn=btn("Open Magisk — Install to Inactive Slot (before reboot)",false);
  ui.magiskBtn.setVisibility(View.GONE);
  ui.magiskBtn.setOnClickListener(v->{
   Intent li=getPackageManager()
    .getLaunchIntentForPackage("com.topjohnwu.magisk");
   if(li!=null)startActivity(li);
   else toast("Magisk app not found — root will be gone after reboot");});
  sheet.addView(ui.magiskBtn);
  ui.rebootBtn=btn("Reboot to finish update",true);
  ui.rebootBtn.setVisibility(View.GONE);
  ui.rebootBtn.setOnClickListener(v->confirmSheet(
   "Reboot to finish?",
   "The update is written to the inactive slot. Rebooting switches "
   +"to it.\n\nZip: "+j.name+"\nDevice: "+curDevice
   +"\nCurrent: "+Build.DISPLAY+"\nNew: "+newBuild
   +"\n\nIf you want to keep root, do Magisk → Install to Inactive "
   +"Slot first. First boot can take several minutes.",
   "Reboot now",()->new Thread(()->{
     try{runSu("reboot");}catch(Exception e){
      runOnUiThread(()->toast("Reboot failed: "+e.getMessage()));}}).start()));
  sheet.addView(ui.rebootBtn);
  ui.deleteBtn=btn("Delete staged copy in /data/ota_package",false);
  ui.deleteBtn.setVisibility(View.GONE);
  ui.deleteBtn.setOnClickListener(v->new Thread(()->{
   try{String o=runSu("rm -f /data/ota_package/sleek-update.zip "
     +"/data/ota_package/sleek-payload_properties.txt; echo deleted");
    romLog(ui,"staged copy: "+o.trim());
    runOnUiThread(()->ui.deleteBtn.setVisibility(View.GONE));
   }catch(Exception e){romLog(ui,"delete staged failed: "+e.getMessage());}
  }).start());
  sheet.addView(ui.deleteBtn);

  if(rom.kind==RomUpdate.PAYLOAD_AB){
   ui.primary=btn("Update now — A/B inactive slot (root)",true);
   ui.primary.setOnClickListener(v->confirmRomFlash(j,ui,
    ()->flashPayload(j,ui)));
   ui.secondary=btn("Stage for recovery instead + reboot to recovery",false);
   ui.secondary.setOnClickListener(v->confirmRomFlash(j,ui,
    ()->stageForRecovery(j,ui)));
  }else if(rom.kind==RomUpdate.RECOVERY){
   ui.primary=btn("Stage zip + reboot to recovery",true);
   ui.primary.setOnClickListener(v->confirmRomFlash(j,ui,
    ()->stageForRecovery(j,ui)));
   ui.secondary=null;
  }else{ // FASTBOOT
   ui.primary=btn("Stage zip to Download (flash via fastboot elsewhere)",true);
   ui.primary.setOnClickListener(v->stageForRecovery(j,ui,true));
   ui.secondary=null;
  }
  sheet.addView(ui.primary);
  if(ui.secondary!=null)sheet.addView(ui.secondary);
  ui.cancelBtn=btn("Cancel update (asks update_engine to stop)",false);
  ui.cancelBtn.setVisibility(View.GONE);
  ui.cancelBtn.setOnClickListener(v->confirmSheet(
   "Cancel the update?",
   "Sleek asks update_engine to cancel — it does not kill the engine "
   +"mid-write. The running slot is untouched either way; the "
   +"inactive slot may be left incomplete and will be rewritten by "
   +"the next update attempt.",
   "Cancel update",()->new Thread(()->{
     try{romLog(ui,"cancel: "+runSu(shellQuote(ui.uePath)+" --cancel 2>&1").trim());}
     catch(Exception e){romLog(ui,"cancel failed: "+e.getMessage());}}).start()));
  sheet.addView(ui.cancelBtn);
  ui.closeBtn=btn("Close — change nothing",false);
  ui.closeBtn.setOnClickListener(v->{if(!ui.flashing)d.dismiss();});
  sheet.addView(ui.closeBtn);
  applyPoppins(sheet);d.setContentView(sheet);centerDialog(d,0.94f,0.92f);
  d.show();
  updateRomGate(j,ui);
  romProbe(j,ui); // read-only; fills slot/engine/TWRP/Magisk facts
 }
 void updateRomGate(Job j,RomUi ui){
  if(ui.primary==null)return;
  boolean acksOk=true;
  for(CheckBox cb:ui.acks)if(!cb.isChecked())acksOk=false;
  int[] batt=batteryState();
  boolean battOk=batt[0]>=30;
  long free=freeDataBytes();
  boolean spaceOk=free<0||free>j.totalSize+300L*1024*1024;
  boolean ueOk=!(j.rom.kind==RomUpdate.PAYLOAD_AB
   &&ui.ueKnown&&!ui.uePresent);
  boolean ok=acksOk&&battOk&&spaceOk&&ueOk&&ui.hardBlock==null
   &&!ui.flashing&&!ui.finishedOk;
  if(j.rom.kind==RomUpdate.FASTBOOT)ok=!ui.flashing; // staging only
  ui.primary.setEnabled(ok);
  if(ui.secondary!=null)
   ui.secondary.setEnabled(acksOk&&battOk&&spaceOk&&!ui.flashing
    &&!ui.finishedOk&&!ui.secondaryBlock);
  if(ui.state!=null&&!ui.flashing&&!ui.finishedOk){
   String why=ui.hardBlock!=null?ui.hardBlock
    :!battOk?"Charge to at least 30% first (now "
      +(batt[0]<0?"unknown":batt[0]+"%")+")."
    :!spaceOk?"Not enough free space to stage this zip."
    :!ueOk?"update_engine_client not found on this ROM — use "
      +"Stage for recovery instead."
    :!acksOk?"Tick every pre-flight item to enable the update."
    :"Ready. Nothing has been flashed yet.";
   ui.state.setText(why);}}
 void confirmRomFlash(Job j,RomUi ui,Runnable go){
  RomUpdate.Info rom=j.rom;
  int[] batt=batteryState();
  if(batt[0]<30){toast("Battery under 30% — charge first");
   updateRomGate(j,ui);return;}
  String newBuild=!rom.display.isEmpty()?rom.display:j.version;
  confirmSheet("Flash this ROM zip?",
   "Zip: "+j.name+" ("+fmtSize(j.totalSize)+")"
   +"\nType: "+RomUpdate.kindLabel(rom.kind)
   +"\nFor device: "+(rom.devices.isEmpty()?"not stated"
     :String.join(", ",rom.devices))
   +"\nThis phone: "+Build.DEVICE
   +(slotSuffix().isEmpty()?"":" (slot "+slotSuffix().toUpperCase(Locale.ROOT)+")")
   +"\nCurrent build: "+Build.DISPLAY
   +"\nNew build: "+newBuild
   +"\nBattery: "+(batt[0]<0?"unknown":batt[0]+"%")
   +"\n\nThis is the last confirm before a root command runs. "
   +"Sleek will not reboot on its own.",
   "Yes — start",go);}
 void romProbe(Job j,RomUi ui){
  new Thread(()->{
   romLog(ui,"probe (root, read-only)…");
   try{String out=runSu(
     "id; echo SLOT=$(getprop ro.boot.slot_suffix); "
     +"echo UE=$(command -v update_engine_client 2>/dev/null "
     +"|| ls /system/bin/update_engine_client 2>/dev/null || echo MISSING); "
     +"if [ -d /sdcard/TWRP ] || [ -d /data/media/0/TWRP ]; "
     +"then echo TWRP=yes; else echo TWRP=no; fi; "
     +"echo MAGISK_BIN=$(command -v magisk 2>/dev/null || echo none); "
     +"echo OTA_DIR=$(ls -ld /data/ota_package 2>/dev/null || echo missing); "
     +"df /data 2>/dev/null | tail -1");
    for(String line:out.split("\n"))romLog(ui,"probe: "+line.trim());
    // Only trust the verdict if the probe actually ran (root granted):
    // a denied su must not read as "update_engine missing".
    ui.ueKnown=out.contains("SLOT=");
    ui.uePresent=ui.ueKnown&&!out.contains("UE=MISSING")&&out.contains("UE=/");
    for(String line:out.split("\n"))if(line.trim().startsWith("UE=/"))
     ui.uePath=line.trim().substring(3);
    ui.twrp=out.contains("TWRP=yes");
    romLog(ui,"probe verdict: update_engine_client "
     +(!ui.ueKnown?"unknown (probe did not run — root?)"
       :ui.uePresent?"present at "+ui.uePath:"MISSING")
     +", TWRP folder "+(ui.twrp?"found":"not found")
     +", Magisk app "+(magiskAppInstalled()?"installed":"not found"));
   }catch(Exception e){
    romLog(ui,"probe failed (root denied/unavailable?): "+e.getMessage());
    romLog(ui,"Flashing needs root — grant Sleek in Magisk/KernelSU, "
     +"then Probe again.");}
   runOnUiThread(()->updateRomGate(j,ui));
  }).start();}
 long[] payloadOffsetInZip(File src)throws Exception{
  try(RandomAccessFile raf=new RandomAccessFile(src,"r")){
   long len=raf.length();
   int tailLen=(int)Math.min(len,65557);
   byte[] tail=new byte[tailLen];
   raf.seek(len-tailLen);raf.readFully(tail);
   long[] cd=RomUpdate.findCentralDir(tail,len);
   if(cd==null)throw new Exception(
    "zip central directory not found (zip64?) — direct A/B route "
    +"unavailable, stage for recovery instead");
   if(cd[1]>16L*1024*1024)throw new Exception("central directory too large");
   byte[] cdBytes=new byte[(int)cd[1]];
   raf.seek(cd[0]);raf.readFully(cdBytes);
   long[] ent=RomUpdate.centralEntry(cdBytes,"payload.bin");
   if(ent==null)throw new Exception("payload.bin entry not found in zip");
   if(ent[2]!=0)throw new Exception(
    "payload.bin is compressed (method "+ent[2]+") — update_engine "
    +"needs it stored; stage for recovery instead");
   byte[] local=new byte[64];
   raf.seek(ent[0]);raf.readFully(local);
   long dataOff=RomUpdate.localDataOffset(local);
   if(dataOff<0)throw new Exception("payload.bin local header unreadable");
   return new long[]{ent[0]+dataOff,ent[1]};}}
 void flashPayload(Job j,RomUi ui){
  ui.flashing=true;ui.d.setCancelable(false);
  ui.d.setCanceledOnTouchOutside(false);
  ui.prog.setVisibility(View.VISIBLE);
  ui.cancelBtn.setVisibility(View.VISIBLE);
  ui.closeBtn.setText("Flashing — keep Sleek open");
  ui.closeBtn.setEnabled(false);
  if(ui.probeBtn!=null)ui.probeBtn.setEnabled(false);
  updateRomGate(j,ui);
  ui.state.setText("Updating the inactive slot… keep the phone awake "
   +"and plugged in. The running system stays usable.");
  new Thread(()->{
   boolean ok=false;String failMsg=null;
   try{
    long[] off=payloadOffsetInZip(j.sourceFile);
    romLog(ui,"payload.bin inside zip: offset="+off[0]+" size="+off[1]);
    String headers=RomUpdate.payloadHeaders(j.rom.payloadProps);
    romLog(ui,"headers:\n"+headers);
    romLog(ui,"staging zip to /data/ota_package/sleek-update.zip …");
    String stage=runSu(
     "mkdir -p /data/ota_package && "
     +"cp "+shellQuote(j.sourceFile.getAbsolutePath())
     +" /data/ota_package/sleek-update.zip.tmp && "
     +"mv /data/ota_package/sleek-update.zip.tmp "
     +"/data/ota_package/sleek-update.zip && "
     +"chmod 644 /data/ota_package/sleek-update.zip && "
     +"(chown system:cache /data/ota_package/sleek-update.zip 2>/dev/null || chown system:system /data/ota_package/sleek-update.zip 2>/dev/null || true) && "
     +"(restorecon /data/ota_package/sleek-update.zip 2>/dev/null || true) && "
     +"SZ=$(stat -c %s /data/ota_package/sleek-update.zip); "
     +"echo STAGED_SIZE=$SZ; "
     +"if [ \"$SZ\" != \""+j.sourceFile.length()+"\" ]; "
     +"then echo STAGE_MISMATCH; exit 1; fi; echo STAGED_OK");
    for(String line:stage.split("\n"))romLog(ui,"stage: "+line.trim());
    if(!stage.contains("STAGED_OK"))
     throw new Exception("staging failed or size mismatch — nothing flashed");
    String cmd=shellQuote(ui.uePath)+" --update --follow "
     +"--payload=file:///data/ota_package/sleek-update.zip "
     +"--offset="+off[0]+" --size="+off[1]
     +" --headers="+shellQuote(headers)+" 2>&1";
    romLog(ui,"running: update_engine_client --update --follow "
     +"--payload=file:///data/ota_package/sleek-update.zip "
     +"--offset="+off[0]+" --size="+off[1]+" --headers=<payload_properties>");
    final boolean[] needReboot={false};
    int rc=runSuStream(cmd,line->{
     romLog(ui,line);
     if(line.contains("UPDATED_NEED_REBOOT")
        ||line.toLowerCase(Locale.ROOT).contains("need reboot")
        ||line.toLowerCase(Locale.ROOT).contains("update succeeded"))
      needReboot[0]=true;});
    romLog(ui,"update_engine_client exit="+rc
     +" needRebootMarker="+needReboot[0]);
    if(rc==0||needReboot[0]){ok=true;
     if(rc!=0)romLog(ui,"client exit "+rc+" but engine reported "
      +"UPDATED_NEED_REBOOT — treated as success.");
     if(!needReboot[0])romLog(ui,"exit 0 without an explicit "
      +"NEED_REBOOT marker — treated as success, but read the log "
      +"above before rebooting.");}
    else failMsg="update_engine exited "+rc
     +" — running slot untouched, read the log (timestamp/device/"
     +"signature refusals show there).";
   }catch(Exception e){failMsg=e.getMessage();}
   final boolean fok=ok;final String ffail=failMsg;
   runOnUiThread(()->{
    ui.flashing=false;ui.finishedOk=fok;
    ui.prog.setVisibility(View.GONE);
    ui.cancelBtn.setVisibility(View.GONE);
    ui.closeBtn.setEnabled(true);ui.closeBtn.setText("Close");
    if(ui.probeBtn!=null)ui.probeBtn.setEnabled(true);
    ui.d.setCancelable(true);
    if(fok){
     ui.state.setText("✓ Update written to the inactive slot. "
      +"To keep root: Magisk → Install → Install to Inactive Slot "
      +"(after OTA) BEFORE rebooting. Then reboot to finish. "
      +"The old build stays on the other slot as rollback until "
      +"the new one boots cleanly.");
     ui.rebootBtn.setVisibility(View.VISIBLE);
     if(magiskAppInstalled())ui.magiskBtn.setVisibility(View.VISIBLE);
     ui.deleteBtn.setVisibility(View.VISIBLE);
     recordHistory("ROM update staged to inactive slot: "+j.name);
     toast("✓ ROM update ready — Magisk inactive-slot step, then reboot");
     notifyResult("rom:"+Build.DEVICE,"✓ ROM update ready to reboot",
      j.name+"\nDo Magisk Install to Inactive Slot first if you want root.");
    }else{
     ui.state.setText("✗ Update failed: "+ffail
      +" Staged zip kept in /data/ota_package for retry/inspection.");
     ui.deleteBtn.setVisibility(View.VISIBLE);
     recordHistory("ROM update FAILED: "+j.name+" — "+ffail);
     toast("✗ ROM update failed — running slot untouched, see log");
     notifyResult("rom:"+Build.DEVICE,"✗ ROM update failed",
      j.name+"\n"+ffail);
    }
    updateRomGate(j,ui);});
  }).start();}
 void stageForRecovery(Job j,RomUi ui){stageForRecovery(j,ui,false);}
 void stageForRecovery(Job j,RomUi ui,boolean stageOnly){
  ui.flashing=true;updateRomGate(j,ui);
  if(ui.probeBtn!=null)ui.probeBtn.setEnabled(false);
  ui.prog.setVisibility(View.VISIBLE);
  String safeTmp=j.name.replaceAll("[^A-Za-z0-9._-]","_");
  if(!safeTmp.toLowerCase(Locale.ROOT).endsWith(".zip"))
   safeTmp+=".zip";
  final String safeName=safeTmp;
  final String dest="/sdcard/Download/SleekROM/"+safeName;
  new Thread(()->{
   boolean ok=false,ors=false;String failMsg=null;
   try{
    String out=runSu(
     "mkdir -p /sdcard/Download/SleekROM && "
     +"cp "+shellQuote(j.sourceFile.getAbsolutePath())
     +" "+shellQuote(dest)+" && chmod 644 "+shellQuote(dest)+" && "
     +"SZ=$(stat -c %s "+shellQuote(dest)+"); echo STAGED_SIZE=$SZ; "
     +"if [ \"$SZ\" != \""+j.sourceFile.length()+"\" ]; "
     +"then echo STAGE_MISMATCH; exit 1; fi; "
     +"if [ -d /sdcard/TWRP ] || [ -d /data/media/0/TWRP ]; then "
     +"mkdir -p /cache/recovery && "
     +"printf 'install "+dest+"\\n' > /cache/recovery/openrecoveryscript && "
     +"echo ORS=yes; else echo ORS=no; fi; echo STAGED_OK");
    for(String line:out.split("\n"))romLog(ui,"stage: "+line.trim());
    ors=out.contains("ORS=yes");
    ok=out.contains("STAGED_OK");
    if(!ok)failMsg="staging failed or size mismatch";
   }catch(Exception e){failMsg=e.getMessage();}
   final boolean fok=ok,fors=ors;final String ffail=failMsg;
   runOnUiThread(()->{
    ui.flashing=false;ui.prog.setVisibility(View.GONE);
    if(ui.probeBtn!=null)ui.probeBtn.setEnabled(true);
    if(fok){
     recordHistory("ROM zip staged for recovery: "+dest
      +(fors?" (OpenRecoveryScript written)":""));
     toast("✓ Staged to Download/SleekROM/"+safeName);
     notifyResult("rom:"+Build.DEVICE,"ROM zip staged for recovery",
      dest);
     if(stageOnly){
      ui.state.setText("✓ Staged at "+dest+". Flash it with fastboot "
       +"from another phone/PC — Sleek does not flash images directly.");
      updateRomGate(j,ui);return;}
     ui.state.setText("✓ Staged at "+dest
      +(fors?" and OpenRecoveryScript written — TWRP should install "
        +"it on entering recovery."
        :". No TWRP detected, so recovery will not auto-install: "
        +"in RR/Lineage recovery tap Apply update → Apply from SD "
        +"card / internal storage and pick Download/SleekROM/"
        +safeName+" (exact wording varies), or Apply from ADB and "
        +"sideload from another phone/PC."));
     confirmSheet("Reboot to recovery now?",
      "Staged: "+dest+"\nDevice: "+Build.DEVICE
      +"\nCurrent: "+Build.DISPLAY
      +"\nNew: "+(!j.rom.display.isEmpty()?j.rom.display:j.version)
      +(fors?"\n\nTWRP script written — it should start installing "
        +"by itself. Watch it; do not reboot mid-flash."
        :"\n\nIn recovery: Apply update → choose the staged zip "
        +"from internal storage (Download/SleekROM/"+safeName+"), "
        +"confirm, and let it finish. Dirty update keeps data; "
        +"if it bootloops, the other slot / old zip is your way back.")
      +"\n\nRoot/Magisk: reflash or install to inactive slot per "
      +"your recovery's flow before first boot if you want root kept.",
      "Reboot to recovery",()->new Thread(()->{
        try{runSu("reboot recovery");}catch(Exception e){
         runOnUiThread(()->toast(
          "Reboot failed: "+e.getMessage()));}}).start());
    }else{
     ui.state.setText("✗ Staging failed: "+ffail);
     toast("✗ ROM staging failed — see log");
    }
    updateRomGate(j,ui);});
  }).start();}

 // ---------- Universal: find packages / attach OBB / app action sheet ----------
 void findPackages(){setStatus("Scanning Downloads for packages…");
  new Thread(()->{List<String[]> found=new ArrayList<>();
   try{Uri col=Build.VERSION.SDK_INT>=29?MediaStore.Downloads.EXTERNAL_CONTENT_URI
     :MediaStore.Files.getContentUri("external");
    String[] proj={MediaStore.MediaColumns._ID,MediaStore.MediaColumns.DISPLAY_NAME,MediaStore.MediaColumns.SIZE};
    try(Cursor c=getContentResolver().query(col,proj,null,null,MediaStore.MediaColumns.DATE_MODIFIED+" DESC")){
     if(c!=null)while(c.moveToNext()&&found.size()<40){
      String name=c.getString(1);if(name==null)continue;
      String ln=name.toLowerCase(Locale.ROOT);
      if(!(ln.endsWith(".apk")||ln.endsWith(".apks")||ln.endsWith(".xapk")||ln.endsWith(".apkm")||ln.endsWith(".zip")))continue;
      Uri u=ContentUris.withAppendedId(col,c.getLong(0));
      found.add(new String[]{name+"  ("+fmtSize(c.getLong(2))+")",u.toString()});}}
   }catch(Exception e){runOnUiThread(()->setStatus("Scan failed: "+e.getMessage()));return;}
   runOnUiThread(()->{if(found.isEmpty()){
     setStatus("No packages found in Downloads.");
     new AlertDialog.Builder(this).setTitle("No packages found in Downloads")
      .setMessage("Android only lets Sleek scan Downloads it can see. The file may be "
       +"in another folder, or all-files access may be off.")
      .setPositiveButton("Browse files",(d,w)->pickFiles(true))
      .setNeutralButton("All-files access",(d,w)->requestAllFiles())
      .setNegativeButton("Cancel",null).show();return;}
    String[] names=new String[found.size()];
    for(int i=0;i<found.size();i++)names[i]=found.get(i)[0];
    showMenu("Found packages ("+found.size()+")",names,idx->addUri(Uri.parse(found.get(idx)[1]),true));});
  }).start();}
 void attachObb(Job j,Uri uri){setStatus("Attaching OBB…");
  new Thread(()->{try{String name=displayName(uri);
    if(!name.toLowerCase(Locale.ROOT).endsWith(".obb"))throw new Exception("Not an .obb file: "+name);
    File dir=new File(getCacheDir(),"obb"+System.currentTimeMillis());dir.mkdirs();
    File f=new File(dir,name);
    try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(f)){
     byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);}
    Part part=new Part();part.name=name;part.file=f;part.size=f.length();part.obb=true;part.selected=true;
    runOnUiThread(()->{j.parts.add(part);j.totalSize+=part.size;
     setStatus("OBB attached: "+name+" ("+fmtSize(part.size)+")");
     toast("OBB attached");
     if(activeSheet!=null&&activeSheet.isShowing()){try{activeSheet.dismiss();}catch(Exception ignored){}
      handler.postDelayed(()->showInstallPopup(j),350);}
     else build();});
   }catch(Exception e){runOnUiThread(()->setStatus("Attach OBB failed: "+e.getMessage()));}}).start();}
 void rootAppAction(String label,String cmd){setStatus(label+"…");
  new Thread(()->{try{String o=runSu(cmd);
    runOnUiThread(()->{setStatus(label+": "+(o.trim().isEmpty()?"done":o.trim()));
     recordHistory(label+" — "+o.trim());appCache=null;if(tab==2)build();});
   }catch(Exception e){runOnUiThread(()->setStatus(label+" failed: "+e.getMessage()));}}).start();}
 void shareApk(ApplicationInfo ai){setStatus("Preparing APK to share…");
  new Thread(()->{try{File dir=new File(getCacheDir(),"share");dir.mkdirs();
    File f=new File(dir,ai.packageName+".apk");
    try(InputStream in=new FileInputStream(ai.sourceDir);OutputStream out=new FileOutputStream(f)){
     byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);}
    Uri u=Uri.parse("content://"+getPackageName()+".fileprovider/share/"+f.getName());
    Intent sh=new Intent(Intent.ACTION_SEND);
    sh.setType("application/vnd.android.package-archive");sh.putExtra(Intent.EXTRA_STREAM,u);
    sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    runOnUiThread(()->{try{startActivity(Intent.createChooser(sh,"Share APK"));}
     catch(Exception e){setStatus(e.getMessage());}});
   }catch(Exception e){runOnUiThread(()->setStatus("Share failed: "+e.getMessage()));}}).start();}
 void showAppSheet(ApplicationInfo ai,String label){
  boolean enabled=ai.enabled;
  showMenu(label,new String[]{"Open app","Details","Extract APK/APKS","Share APK","App info",
   "Copy package name","Force stop (root)",enabled?"Disable (root)":"Enable (root)",
   "Clear cache (root)","Uninstall"},idx->{
   if(idx==0){Intent li=getPackageManager().getLaunchIntentForPackage(ai.packageName);
    if(li!=null)startActivity(li);else toast("No launchable activity");}
   else if(idx==1)showInstalledDetails(ai);
   else if(idx==2)extractApp(ai);
   else if(idx==3)shareApk(ai);
   else if(idx==4){try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+ai.packageName)));}catch(Exception e){setStatus(e.getMessage());}}
   else if(idx==5)copyText("package",ai.packageName);
   else if(idx==6)rootAppAction("Force stop "+ai.packageName,"am force-stop "+shellQuote(ai.packageName));
   else if(idx==7)rootAppAction((enabled?"Disable ":"Enable ")+ai.packageName,
     enabled?"pm disable-user --user 0 "+shellQuote(ai.packageName):"pm enable "+shellQuote(ai.packageName));
   else if(idx==8)rootAppAction("Clear cache "+ai.packageName,
     Build.VERSION.SDK_INT>=34?"pm clear --cache-only "+shellQuote(ai.packageName)
      :"rm -rf "+shellQuote("/data/data/"+ai.packageName+"/cache")+"/*");
   else{try{startActivity(new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+ai.packageName)));}
    catch(Exception e){setStatus(e.getMessage());}}});}
}
