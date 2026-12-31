package com.sleekinstallerreborn.app;
// Pure ROM/update-zip logic — no Android dependencies, unit-testable
// (tests/RomUpdateTest.java). Original code.
//
// Sleek Installer v3.5.2: opening a Resurrection Remix (or other) ROM
// zip must NOT be treated as an APK bundle. This helper classifies a
// zip from its entry names + the small text entries MainActivity reads
// (payload_properties.txt, META-INF/com/android/metadata,
// updater-script, build.prop), parses device asserts / fingerprints /
// build dates, and decides newer/older/same and device match. All
// flashing decisions in MainActivity go through these verdicts; a
// wrong-device zip is a hard block unless the user explicitly ticks
// the advanced override AND confirms again.
import java.util.*;
import java.util.regex.*;

public final class RomUpdate{
 private RomUpdate(){}

 // Zip kinds.
 public static final int NOT_ROM=0;      // APK/bundle/module/gapps/other
 public static final int PAYLOAD_AB=1;   // payload.bin A/B OTA (update_engine)
 public static final int RECOVERY=2;     // recovery-flashable (update-binary)
 public static final int FASTBOOT=3;     // fastboot image zip (no direct route)
 // Device verdicts.
 public static final int DEV_MATCH=0,DEV_MISMATCH=1,DEV_UNKNOWN=2;
 // Build-age verdicts (new zip vs running build).
 public static final int AGE_NEWER=0,AGE_OLDER=1,AGE_SAME=2,AGE_UNKNOWN=3;

 public static final class Info{
  public int kind=NOT_ROM;
  public String fileName="";
  public String romName="";        // e.g. Resurrection Remix, LineageOS, or ""
  public String display="";        // ro.build.display.id / version string
  public String version="";        // ro.modversion / ro.rr.version / ...
  public String android="";        // ro.build.version.release / fingerprint
  public String fingerprint="";    // post-build fingerprint
  public String incremental="";    // post-build-incremental
  public String securityPatch="";
  public long buildDateEpoch=0;    // seconds, 0 = unknown
  public String buildDateText="";
  public List<String> devices=new ArrayList<>(); // asserted codenames
  public boolean incrementalOta=false; // needs exact pre-build
  public String preBuild="";       // pre-build fingerprint (incremental)
  public boolean hasPayloadProps=false;
  public Map<String,String> payloadProps=new LinkedHashMap<>();
  public boolean gappsHint=false;  // zip looks like it carries Google apps
  public boolean vanillaHint=false;// filename says vanilla / no-gapps
  public List<String> notes=new ArrayList<>();
 }

 static String lower(String s){return s==null?"":s.toLowerCase(Locale.ROOT);}

 // ---- classification -------------------------------------------------
 // names: zip entry names (any case, '/' separators).
 // updaterScript: contents of META-INF/com/google/android/updater-script
 // or null. A Magisk module zip also ships update-binary+updater-script,
 // and a GApps zip ships an updater-script — neither is a ROM, and
 // misclassifying either as flashable OS would be dangerous nonsense.
 public static int classify(Collection<String> names,String updaterScript){
  Set<String> n=new HashSet<>();
  for(String s:names)if(s!=null)n.add(lower(s.trim()));
  boolean payload=n.contains("payload.bin");
  boolean payloadProps=n.contains("payload_properties.txt");
  boolean module=n.contains("module.prop")
   ||(updaterScript!=null&&updaterScript.trim().startsWith("#MAGISK"));
  if(module)return NOT_ROM;
  if(payload&&(payloadProps||n.contains("meta-inf/com/android/metadata")
      ||n.contains("care_map.pb")||n.contains("care_map.txt")))
   return PAYLOAD_AB;
  boolean updateBinary=n.contains("meta-inf/com/google/android/update-binary");
  boolean script=n.contains("meta-inf/com/google/android/updater-script");
  boolean systemImage=false,bootImage=false;
  for(String e:n){
   if(e.equals("system.new.dat")||e.equals("system.new.dat.br")
      ||e.equals("system.transfer.list")||e.startsWith("system.patch.dat")
      ||e.equals("vendor.new.dat")||e.equals("vendor.new.dat.br")
      ||e.equals("product.new.dat")||e.equals("product.new.dat.br"))
    systemImage=true;
   if(e.equals("boot.img")||e.equals("init_boot.img"))bootImage=true;
  }
  boolean metadata=n.contains("meta-inf/com/android/metadata");
  if(updateBinary&&script&&(systemImage||metadata||bootImage))
   return RECOVERY;
  if(payload)return PAYLOAD_AB; // payload.bin alone is still an A/B payload
  // Fastboot image zip: partition images + a flash script, no payload.
  boolean flashScript=false;int images=0;
  for(String e:n){
   if(e.endsWith("flash-all.sh")||e.endsWith("flash-all.bat")
      ||e.endsWith("flash_all.sh")||e.endsWith("flash_all.bat"))flashScript=true;
   if(e.endsWith(".img"))images++;
  }
  if(flashScript&&images>=2)return FASTBOOT;
  return NOT_ROM;
 }

 // ---- small text parsers ---------------------------------------------
 // key=value lines (build.prop, metadata, payload_properties.txt).
 // Later duplicate keys win, matching how Android reads props files.
 public static Map<String,String> parseProps(String text){
  Map<String,String> m=new LinkedHashMap<>();
  if(text==null)return m;
  for(String line:text.split("\n")){
   line=line.trim();
   if(line.isEmpty()||line.startsWith("#"))continue;
   int eq=line.indexOf('=');
   if(eq<=0)continue;
   m.put(line.substring(0,eq).trim(),line.substring(eq+1).trim());
  }
  return m;
 }

 // Device codenames asserted by a recovery updater-script, e.g.
 //   assert(getprop("ro.product.device") == "oriole" ||
 //          getprop("ro.build.product") == "oriole" || abort(...));
 // Also the Lineage/RR form: getprop("ro.product.device") == "oriole"
 // anywhere, and abort("E3004: This package is for device: oriole; ...").
 public static List<String> parseAssertDevices(String script){
  LinkedHashSet<String> out=new LinkedHashSet<>();
  if(script==null)return new ArrayList<>(out);
  Pattern p=Pattern.compile(
   "getprop\\(\\s*\"ro\\.(?:product\\.device|build\\.product|product\\.name)\""
   +"\\s*\\)\\s*==\\s*\"([A-Za-z0-9_\\-]+)\"");
  Matcher m=p.matcher(script);
  while(m.find())out.add(lower(m.group(1)));
  Pattern p2=Pattern.compile(
   "(?i)this package is for (?:device|product)[: ]+([A-Za-z0-9_,\\- ]+?)[;\"]");
  Matcher m2=p2.matcher(script);
  while(m2.find())for(String d:m2.group(1).split("[, ]+"))
   if(!d.trim().isEmpty())out.add(lower(d.trim()));
  return new ArrayList<>(out);
 }

 // Fingerprint: brand/product/device:release/id/incremental:type/tags
 public static String[] parseFingerprint(String fp){
  // returns {brand,product,device,release,id,incremental} or null
  if(fp==null)return null;
  Matcher m=Pattern.compile(
   "^([^/]+)/([^/]+)/([^/:]+):([^/]+)/([^/]+)/([^/:]+):").matcher(fp.trim());
  if(!m.find())return null;
  return new String[]{m.group(1),m.group(2),m.group(3),
   m.group(4),m.group(5),m.group(6)};
 }

 // Build date from props/metadata. Values seen in the wild:
 // ro.build.date.utc=1735689600, post-timestamp=1735689600,
 // ro.build.date=Wed Jan  1 00:00:00 UTC 2025.
 public static long parseEpoch(String v){
  if(v==null)return 0;
  v=v.trim();
  try{long n=Long.parseLong(v);
   if(n>100000000000L)n/=1000; // millis -> seconds
   return n>1000000000L?n:0;}catch(Exception e){return 0;}
 }

 static String first(Map<String,String> m,String... keys){
  for(String k:keys){String v=m.get(k);
   if(v!=null&&!v.trim().isEmpty())return v.trim();}
  return "";
 }

 // Merge every source we could read into one Info. Any argument may be
 // null/empty. metadata = META-INF/com/android/metadata contents,
 // buildProp = a build.prop from inside the zip (recovery zips),
 // payloadProps = payload_properties.txt contents.
 public static Info analyze(String fileName,Collection<String> names,
     String metadata,String buildProp,String updaterScript,
     String payloadProps){
  Info in=new Info();
  in.fileName=fileName==null?"":fileName;
  in.kind=classify(names,updaterScript);
  Map<String,String> meta=parseProps(metadata);
  Map<String,String> prop=parseProps(buildProp);
  in.payloadProps=parseProps(payloadProps);
  in.hasPayloadProps=!in.payloadProps.isEmpty();
  in.fingerprint=first(meta,"post-build");
  if(in.fingerprint.isEmpty())
   in.fingerprint=first(prop,"ro.build.fingerprint",
    "ro.system.build.fingerprint","ro.vendor.build.fingerprint");
  in.incremental=first(meta,"post-build-incremental");
  if(in.incremental.isEmpty())
   in.incremental=first(prop,"ro.build.version.incremental");
  in.preBuild=first(meta,"pre-build");
  String otaType=lower(first(meta,"ota-type"));
  // Full OTAs also carry pre-device; only a pre-build fingerprint (or
  // an explicit incremental ota-type) marks an incremental package.
  in.incrementalOta=!in.preBuild.isEmpty()
   ||otaType.contains("incremental");
  in.securityPatch=first(prop,"ro.build.version.security_patch");
  if(in.securityPatch.isEmpty())
   in.securityPatch=first(meta,"post-security-patch-level");
  in.display=first(prop,"ro.build.display.id","ro.build.id");
  in.version=first(prop,"ro.rr.version","ro.resurrection.version",
   "ro.modversion","ro.lineage.version","ro.crdroid.version",
   "ro.build.version.incremental");
  in.android=first(prop,"ro.build.version.release",
   "ro.system.build.version.release");
  String[] fp=parseFingerprint(in.fingerprint);
  if(fp!=null){
   if(in.android.isEmpty())in.android=fp[3];
   if(in.incremental.isEmpty())in.incremental=fp[5];
   if(in.display.isEmpty())in.display=fp[4];
  }
  in.buildDateEpoch=parseEpoch(first(meta,"post-timestamp"));
  if(in.buildDateEpoch==0)
   in.buildDateEpoch=parseEpoch(first(prop,"ro.build.date.utc"));
  in.buildDateText=first(prop,"ro.build.date");
  // Devices: metadata pre-device (comma list), fingerprint device,
  // build.prop device, updater-script asserts — union, deduped.
  LinkedHashSet<String> dev=new LinkedHashSet<>();
  for(String d:first(meta,"pre-device").split("[, ]+"))
   if(!d.trim().isEmpty())dev.add(lower(d.trim()));
  if(fp!=null)dev.add(lower(fp[2]));
  String pd=first(prop,"ro.product.device","ro.build.product",
   "ro.product.system.device","ro.product.vendor.device");
  if(!pd.isEmpty())dev.add(lower(pd));
  dev.addAll(parseAssertDevices(updaterScript));
  in.devices=new ArrayList<>(dev);
  // ROM name from props first, filename second. Never invent one.
  String all=lower(in.display+" "+in.version+" "+in.fileName+" "
   +first(prop,"ro.rr.version","ro.resurrection.version")
   +" "+first(prop,"ro.build.flavor"));
  if(all.contains("resurrection")||all.contains("resurrected")
     ||Pattern.compile("(^|[^a-z])rr[-_ ]?\\d").matcher(all).find()
     ||all.contains("ro.rr."))
   in.romName="Resurrection Remix";
  else if(all.contains("lineage"))in.romName="LineageOS";
  else if(all.contains("crdroid"))in.romName="crDroid";
  else if(all.contains("pixelos")||all.contains("pixel os"))in.romName="PixelOS";
  else if(all.contains("evolution"))in.romName="Evolution X";
  // GApps hints: entries inside a recovery zip, or filename tokens.
  String fn=lower(in.fileName);
  in.vanillaHint=fn.contains("vanilla")||fn.contains("nogapps")
   ||fn.contains("no-gapps")||fn.contains("no_gapps");
  if(fn.contains("gapps")&&!in.vanillaHint)in.gappsHint=true;
  for(String e:names){String el=lower(e);
   if(el.contains("gmscore")||el.contains("phonesky")
      ||el.contains("googleservicesframework")
      ||el.contains("/gapps/")||el.startsWith("gapps/"))
    in.gappsHint=true;}
  if(in.kind==PAYLOAD_AB&&!in.hasPayloadProps)
   in.notes.add("payload_properties.txt missing — update_engine "
    +"headers unavailable, direct A/B route blocked");
  if(in.incrementalOta)
   in.notes.add("incremental OTA — only applies over the exact "
    +"pre-build it was made for");
  return in;
 }

 // ---- verdicts ---------------------------------------------------------
 public static int deviceVerdict(Info in,String currentDevice,
     String currentProduct){
  if(in==null||in.devices.isEmpty())return DEV_UNKNOWN;
  String d=lower(currentDevice==null?"":currentDevice.trim());
  String p=lower(currentProduct==null?"":currentProduct.trim());
  for(String want:in.devices)
   if(want.equals(d)||(!p.isEmpty()&&want.equals(p)))return DEV_MATCH;
  return DEV_MISMATCH;
 }

 // Newer/older/same vs the running build. Build date decides when both
 // sides have one (that is also what update_engine's timestamp check
 // enforces); identical fingerprint is Same; otherwise Unknown — never
 // guess from a version string across different ROMs.
 public static int ageVerdict(Info in,long currentDateEpoch,
     String currentFingerprint){
  if(in==null)return AGE_UNKNOWN;
  if(!in.fingerprint.isEmpty()&&currentFingerprint!=null
     &&in.fingerprint.equals(currentFingerprint.trim()))return AGE_SAME;
  if(in.buildDateEpoch>0&&currentDateEpoch>0){
   if(in.buildDateEpoch>currentDateEpoch)return AGE_NEWER;
   if(in.buildDateEpoch<currentDateEpoch)return AGE_OLDER;
   return AGE_SAME;
  }
  return AGE_UNKNOWN;
 }

 // payload_properties.txt must carry all four headers for
 // update_engine_client --headers, exactly as written in the file.
 public static boolean payloadHeadersOk(Map<String,String> props){
  if(props==null)return false;
  for(String k:new String[]{"FILE_HASH","FILE_SIZE",
      "METADATA_HASH","METADATA_SIZE"})
   if(props.get(k)==null||props.get(k).trim().isEmpty())return false;
  return true;
 }

 // Rebuild the --headers value in canonical order, one KEY=value per
 // line, no trailing spaces. update_engine compares hashes itself;
 // a reordered-but-equal set is accepted by the client, and canonical
 // order keeps the logged command stable/readable.
 public static String payloadHeaders(Map<String,String> props){
  StringBuilder sb=new StringBuilder();
  for(String k:new String[]{"FILE_HASH","FILE_SIZE",
      "METADATA_HASH","METADATA_SIZE"}){
   String v=props==null?null:props.get(k);
   if(v!=null&&!v.trim().isEmpty()){
    if(sb.length()>0)sb.append("\n");
    sb.append(k).append("=").append(v.trim());}}
  return sb.toString();
 }

 // ---- payload.bin offset inside the zip --------------------------------
 // update_engine reads payload.bin straight out of the staged zip when
 // given --offset/--size, so we never extract a multi-GB payload.
 // These parsers work on raw bytes so they are unit-testable; the
 // caller feeds the file tail + central directory + local header.
 static int u16(byte[] b,int o){
  return (b[o]&0xFF)|((b[o+1]&0xFF)<<8);}
 static long u32(byte[] b,int o){
  return (b[o]&0xFFL)|((b[o+1]&0xFFL)<<8)
   |((b[o+2]&0xFFL)<<16)|((b[o+3]&0xFFL)<<24);}
 static long u64(byte[] b,int o){
  return u32(b,o)|(u32(b,o+4)<<32);}

 // tail = last up-to-64KiB+22 bytes of the file, fileLen = full size.
 // Returns {centralDirOffset, centralDirSize} or null. ZIP64 end
 // records are parsed too: big payload zips (>4 GiB, or writers that
 // always emit zip64) must still take the direct A/B route.
 public static long[] findCentralDir(byte[] tail,long fileLen){
  if(tail==null||tail.length<22)return null;
  long tailStart=fileLen-tail.length;
  for(int i=tail.length-22;i>=0;i--){
   if(tail[i]==0x50&&tail[i+1]==0x4B&&tail[i+2]==0x05&&tail[i+3]==0x06){
    long cdSize=u32(tail,i+12),cdOff=u32(tail,i+16);
    if(cdOff==0xFFFFFFFFL||cdSize==0xFFFFFFFFL){
     // ZIP64: locator (20 bytes) sits right before this EOCD and
     // points at the zip64 EOCD record, which carries 64-bit values.
     int loc=i-20;
     if(loc<0||!(tail[loc]==0x50&&tail[loc+1]==0x4B
        &&tail[loc+2]==0x06&&tail[loc+3]==0x07))return null;
     long z64Off=u64(tail,loc+8);
     long z64Idx=z64Off-tailStart;
     if(z64Idx<0||z64Idx+56>tail.length)return null;
     int z=(int)z64Idx;
     if(!(tail[z]==0x50&&tail[z+1]==0x4B&&tail[z+2]==0x06&&tail[z+3]==0x06))
      return null;
     cdSize=u64(tail,z+40);cdOff=u64(tail,z+48);
    }
    if(cdOff<0||cdSize<0||cdOff+cdSize>fileLen)return null;
    return new long[]{cdOff,cdSize};
   }
  }
  return null;
 }

 // cd = central directory bytes. Returns
 // {localHeaderOffset, compressedSize, method} for entryName, or null.
 public static long[] centralEntry(byte[] cd,String entryName){
  if(cd==null)return null;
  int o=0;
  while(o+46<=cd.length){
   if(!(cd[o]==0x50&&cd[o+1]==0x4B&&cd[o+2]==0x01&&cd[o+3]==0x02))break;
   int method=u16(cd,o+10);
   long compSize=u32(cd,o+20);
   int nameLen=u16(cd,o+28),extraLen=u16(cd,o+30),commentLen=u16(cd,o+32);
   long localOff=u32(cd,o+42);
   if(o+46+nameLen>cd.length)break;
   String name;
   try{name=new String(cd,o+46,nameLen,"UTF-8");}
   catch(Exception e){name="";}
   if(name.equals(entryName)){
    long uncompSize=u32(cd,o+24);
    if(compSize==0xFFFFFFFFL||localOff==0xFFFFFFFFL
       ||uncompSize==0xFFFFFFFFL){
     // ZIP64 extra field (0x0001): 64-bit values, in order, only for
     // the fields the classic record marked with the sentinel.
     int ex=o+46+nameLen,exEnd=ex+extraLen;boolean found=false;
     while(ex+4<=exEnd&&ex+4<=cd.length){
      int tag=u16(cd,ex),len=u16(cd,ex+2);
      if(tag==0x0001){int q=ex+4;
       if(uncompSize==0xFFFFFFFFL){if(q+8>cd.length)return null;
        uncompSize=u64(cd,q);q+=8;}
       if(compSize==0xFFFFFFFFL){if(q+8>cd.length)return null;
        compSize=u64(cd,q);q+=8;}
       if(localOff==0xFFFFFFFFL){if(q+8>cd.length)return null;
        localOff=u64(cd,q);q+=8;}
       found=true;break;}
      ex+=4+len;}
     if(!found)return null;}
    return new long[]{localOff,compSize,method};}
   o+=46+nameLen+extraLen+commentLen;
  }
  return null;
 }

 // localHeader = first >=30 bytes at the local header offset.
 // Returns the offset where the entry data starts, relative to the
 // local header start, or -1. Payload must be STORED (method 0) for
 // update_engine to read it in place — checked by the caller.
 public static long localDataOffset(byte[] localHeader){
  if(localHeader==null||localHeader.length<30)return -1;
  if(!(localHeader[0]==0x50&&localHeader[1]==0x4B
       &&localHeader[2]==0x03&&localHeader[3]==0x04))return -1;
  return 30L+u16(localHeader,26)+u16(localHeader,28);
 }

 public static String kindLabel(int kind){
  switch(kind){
   case PAYLOAD_AB:return "A/B payload OTA (update_engine)";
   case RECOVERY:return "Recovery-flashable zip";
   case FASTBOOT:return "Fastboot image zip";
   default:return "Not a ROM zip";
  }
 }
}
