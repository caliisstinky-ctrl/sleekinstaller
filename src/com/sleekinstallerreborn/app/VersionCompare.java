package com.sleekinstallerreborn.app;
// Pure install-kind comparison — no Android dependencies, unit-testable
// (tests/VersionCompareTest.java). Original code.
//
// Kind: 0 new install, 1 update, 2 reinstall (same), 3 downgrade.
//
// Rules (v3.5.1):
//  - Not installed            -> new.
//  - versionCode differs      -> code decides (Android's own rule; a
//    higher code is an update even if the name looks older, and a lower
//    code is a downgrade Android blocks in Session installs).
//  - versionCode equal (or unreadable/zero on either side) -> the
//    version NAME decides: many apps bump only the name (1.2 -> 1.3,
//    same code). Name newer = Update, name older = Downgrade label,
//    same/unparseable = Reinstall. Android allows same-code installs,
//    so a name-only downgrade is NOT blocked and needs no Root; the
//    sheet says so. (The separate Job.downgrade flag stays strictly
//    code-based, because that is what Android enforces.)
//  - versionCode is the long form (major<<32 | minor) on API 28+;
//    comparison uses the full long, display unpacks it (fmtCode).
public final class VersionCompare{
 private VersionCompare(){}

 public static int kind(long newCode,String newName,
                        long installedCode,String installedName){
  if(installedCode<0)return 0;
  if(newCode>0&&installedCode>0&&newCode!=installedCode)
   return newCode>installedCode?1:3;
  int c=compareNames(newName,installedName);
  return c>0?1:c<0?3:2;
 }

 // True only when Android itself will block it as a downgrade.
 public static boolean codeDowngrade(long newCode,long installedCode){
  return installedCode>=0&&newCode>0&&newCode<installedCode;
 }

 // Display a longVersionCode the way humans read it: minor, plus the
 // major part when present (e.g. 4294967297 -> "1 (major 1)").
 public static String fmtCode(long code){
  if(code<0)return "?";
  long major=code>>>32,minor=code&0xFFFFFFFFL;
  return major>0?minor+" (major "+major+")":String.valueOf(minor);
 }

 // Semantic-ish version-name comparison. Returns >0 if a is newer
 // than b, <0 if older, 0 if equal or not confidently comparable.
 // Handles: leading v, dotted numbers (1.10 > 1.9), missing segments
 // (3.5 == 3.5.0), +build metadata (ignored), -prerelease (a release
 // beats its prereleases; prerelease identifiers compare dot by dot,
 // numeric < alphanumeric, shorter < longer when prefix-equal).
 // A core segment with no leading digits makes the name unparseable
 // and the comparison 0 (callers fall back to Reinstall, never a
 // guessed Update/Downgrade).
 public static int compareNames(String a,String b){
  Parsed pa=parse(a),pb=parse(b);
  if(pa==null||pb==null)return 0;
  int n=Math.max(pa.core.length,pb.core.length);
  for(int i=0;i<n;i++){
   long x=i<pa.core.length?pa.core[i]:0;
   long y=i<pb.core.length?pb.core[i]:0;
   if(x!=y)return x>y?1:-1;
   String sx=i<pa.suffix.length?pa.suffix[i]:"";
   String sy=i<pb.suffix.length?pb.suffix[i]:"";
   int sc=compareSuffix(sx,sy);
   if(sc!=0)return sc;
  }
  // Equal cores: no prerelease beats a prerelease.
  if(pa.pre==null&&pb.pre==null)return 0;
  if(pa.pre==null)return 1;
  if(pb.pre==null)return -1;
  int m=Math.max(pa.pre.length,pb.pre.length);
  for(int i=0;i<m;i++){
   if(i>=pa.pre.length)return -1;
   if(i>=pb.pre.length)return 1;
   String x=pa.pre[i],y=pb.pre[i];
   boolean xn=isNumeric(x),yn=isNumeric(y);
   if(xn&&yn){
    long xv=parseLongSafe(x),yv=parseLongSafe(y);
    if(xv!=yv)return xv>yv?1:-1;
   }else if(xn!=yn)return xn?-1:1;
   else{int c=x.compareTo(y);if(c!=0)return c>0?1:-1;}
  }
  return 0;
 }

 // Suffix glued to a numeric segment, e.g. the "a" in 1.2a. Empty
 // (plain release segment) beats a lettered one (1.2 > 1.2a, the
 // usual rc/beta convention); two suffixes compare naturally so
 // 1.2a < 1.2b and rc1 < rc2.
 private static int compareSuffix(String x,String y){
  if(x.equals(y))return 0;
  if(x.isEmpty())return 1;
  if(y.isEmpty())return -1;
  return naturalCompare(x,y);
 }

 private static int naturalCompare(String x,String y){
  int i=0,j=0;
  while(i<x.length()&&j<y.length()){
   char cx=x.charAt(i),cy=y.charAt(j);
   if(Character.isDigit(cx)&&Character.isDigit(cy)){
    int si=i,sj=j;
    while(i<x.length()&&Character.isDigit(x.charAt(i)))i++;
    while(j<y.length()&&Character.isDigit(y.charAt(j)))j++;
    long xv=parseLongSafe(x.substring(si,i));
    long yv=parseLongSafe(y.substring(sj,j));
    if(xv!=yv)return xv>yv?1:-1;
   }else{
    if(cx!=cy)return cx>cy?1:-1;
    i++;j++;
   }
  }
  if(i<x.length())return 1;
  if(j<y.length())return -1;
  return 0;
 }

 private static final class Parsed{
  long[] core;String[] suffix;String[] pre;
 }

 private static Parsed parse(String s){
  if(s==null)return null;
  s=s.trim();
  if(s.isEmpty()||s.equals("?"))return null;
  if(s.length()>1&&(s.charAt(0)=='v'||s.charAt(0)=='V')
     &&Character.isDigit(s.charAt(1)))s=s.substring(1);
  int plus=s.indexOf('+');
  if(plus>=0)s=s.substring(0,plus); // build metadata never orders
  String pre=null;
  int dash=s.indexOf('-');
  if(dash>=0){pre=s.substring(dash+1);s=s.substring(0,dash);}
  if(s.isEmpty())return null;
  String[] parts=s.split("\\.",-1);
  Parsed p=new Parsed();
  p.core=new long[parts.length];
  p.suffix=new String[parts.length];
  for(int i=0;i<parts.length;i++){
   String part=parts[i].trim();
   int k=0;
   while(k<part.length()&&Character.isDigit(part.charAt(k)))k++;
   if(k==0)return null; // non-numeric core: not confidently comparable
   p.core[i]=parseLongSafe(part.substring(0,k));
   p.suffix[i]=part.substring(k).toLowerCase(java.util.Locale.ROOT);
  }
  if(pre!=null&&!pre.trim().isEmpty())
   p.pre=pre.trim().toLowerCase(java.util.Locale.ROOT).split("\\.",-1);
  return p;
 }

 private static boolean isNumeric(String s){
  if(s.isEmpty())return false;
  for(int i=0;i<s.length();i++)if(!Character.isDigit(s.charAt(i)))return false;
  return true;
 }

 private static long parseLongSafe(String s){
  try{return Long.parseLong(s);}catch(Exception e){return Long.MAX_VALUE;}
 }
}
