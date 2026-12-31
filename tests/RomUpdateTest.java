package com.sleekinstallerreborn.app;
// Pure-logic tests for RomUpdate with synthetic metadata — no real ROM.
// Run: javac -d /tmp/romt src/.../RomUpdate.java tests/RomUpdateTest.java
//      java -cp /tmp/romt com.sleekinstallerreborn.app.RomUpdateTest
import java.util.*;
import java.io.*;
import java.util.zip.*;

public class RomUpdateTest{
 static int pass=0,fail=0;
 static void eq(Object got,Object want,String label){
  if(Objects.equals(got,want)){pass++;}
  else{fail++;System.out.println("FAIL "+label+": got="+got+" want="+want);}}
 static void ok(boolean cond,String label){eq(cond,true,label);}

 static final String META_FULL=
  "ota-type=AB\npre-device=oriole\n"
  +"post-build=google/oriole/oriole:15/AP4A.241205.013/20250101:user/release-keys\n"
  +"post-build-incremental=20250101\npost-timestamp=1735689600\n"
  +"post-security-patch-level=2025-01-05\n";
 static final String PAYLOAD_PROPS=
  "FILE_HASH=abc123=\nFILE_SIZE=2000000000\n"
  +"METADATA_HASH=def456=\nMETADATA_SIZE=123456\n";
 static final String ASSERT_SCRIPT=
  "assert(getprop(\"ro.product.device\") == \"oriole\" || "
  +"getprop(\"ro.build.product\") == \"oriole\" || "
  +"abort(\"E3004: This package is for device: oriole; "
  +"this device is \" + getprop(\"ro.product.device\") + \".\"););\n"
  +"package_extract_file(\"boot.img\", \"/dev/block/by-name/boot\");\n";
 static final String BUILD_PROP=
  "ro.build.display.id=ResurrectionRemix-8.7.3-20250101-oriole\n"
  +"ro.rr.version=8.7.3\nro.build.version.release=15\n"
  +"ro.product.device=oriole\nro.build.date.utc=1735689600\n"
  +"ro.build.version.security_patch=2025-01-05\n"
  +"ro.build.fingerprint=google/oriole/oriole:15/AP4A.241205.013/20250101:user/release-keys\n";

 public static void main(String[] a)throws Exception{
  // --- classification ---
  eq(RomUpdate.classify(Arrays.asList(
    "payload.bin","payload_properties.txt","care_map.pb",
    "META-INF/com/android/metadata"),null),
   RomUpdate.PAYLOAD_AB,"payload AB zip");
  eq(RomUpdate.classify(Arrays.asList(
    "META-INF/com/google/android/update-binary",
    "META-INF/com/google/android/updater-script",
    "system.new.dat.br","system.transfer.list","boot.img"),
    ASSERT_SCRIPT),
   RomUpdate.RECOVERY,"recovery ROM zip");
  eq(RomUpdate.classify(Arrays.asList(
    "META-INF/com/google/android/update-binary",
    "META-INF/com/google/android/updater-script","module.prop"),
    "#MAGISK\n"),
   RomUpdate.NOT_ROM,"magisk module is not a ROM");
  eq(RomUpdate.classify(Arrays.asList(
    "META-INF/com/google/android/update-binary",
    "META-INF/com/google/android/updater-script",
    "Core/gmscore.apk","installer.sh"),"ui_print(\"GApps\");"),
   RomUpdate.NOT_ROM,"gapps zip is not a ROM");
  eq(RomUpdate.classify(Arrays.asList(
    "AndroidManifest.xml","classes.dex","res/drawable/ic.xml"),null),
   RomUpdate.NOT_ROM,"single APK is not a ROM");
  eq(RomUpdate.classify(Arrays.asList(
    "base.apk","split_config.arm64_v8a.apk","toc.pb"),null),
   RomUpdate.NOT_ROM,"APK bundle is not a ROM");
  eq(RomUpdate.classify(Arrays.asList(
    "flash-all.sh","boot.img","system.img","vendor.img","vbmeta.img"),null),
   RomUpdate.FASTBOOT,"fastboot image zip");
  eq(RomUpdate.classify(Arrays.asList("payload.bin"),null),
   RomUpdate.PAYLOAD_AB,"bare payload.bin still payload");

  // --- full analyze: payload RR zip ---
  RomUpdate.Info in=RomUpdate.analyze(
   "ResurrectionRemix-8.7.3-20250101-oriole-OFFICIAL.zip",
   Arrays.asList("payload.bin","payload_properties.txt",
    "META-INF/com/android/metadata"),
   META_FULL,null,null,PAYLOAD_PROPS);
  eq(in.kind,RomUpdate.PAYLOAD_AB,"analyze kind payload");
  eq(in.romName,"Resurrection Remix","RR name from filename");
  eq(in.devices,Arrays.asList("oriole"),"devices from metadata+fingerprint");
  eq(in.android,"15","android from fingerprint");
  eq(in.incremental,"20250101","incremental");
  eq(in.buildDateEpoch,1735689600L,"build date epoch");
  eq(in.incrementalOta,false,"full OTA not incremental");
  ok(RomUpdate.payloadHeadersOk(in.payloadProps),"headers ok");
  eq(RomUpdate.payloadHeaders(in.payloadProps),
   "FILE_HASH=abc123=\nFILE_SIZE=2000000000\n"
   +"METADATA_HASH=def456=\nMETADATA_SIZE=123456","headers canonical");
  ok(!RomUpdate.payloadHeadersOk(
    RomUpdate.parseProps("FILE_HASH=x\nFILE_SIZE=1\n")),
   "headers missing keys rejected");

  // --- recovery zip with build.prop + assert ---
  RomUpdate.Info rec=RomUpdate.analyze("rr-oriole.zip",
   Arrays.asList("META-INF/com/google/android/update-binary",
    "META-INF/com/google/android/updater-script",
    "system.new.dat.br","boot.img"),
   null,BUILD_PROP,ASSERT_SCRIPT,null);
  eq(rec.kind,RomUpdate.RECOVERY,"analyze kind recovery");
  eq(rec.romName,"Resurrection Remix","RR name from props");
  eq(rec.version,"8.7.3","rr version");
  eq(rec.display,"ResurrectionRemix-8.7.3-20250101-oriole","display id");
  eq(rec.devices,Arrays.asList("oriole"),"devices deduped");
  eq(rec.securityPatch,"2025-01-05","security patch");

  // --- assert parsing variants ---
  eq(RomUpdate.parseAssertDevices(ASSERT_SCRIPT),
   Arrays.asList("oriole"),"assert oriole");
  eq(RomUpdate.parseAssertDevices(
    "assert(getprop(\"ro.product.device\") == \"raven\" || "
    +"getprop(\"ro.product.device\") == \"oriole\" || abort(\"no\"));"),
   Arrays.asList("raven","oriole"),"assert multi-device");
  eq(RomUpdate.parseAssertDevices("ui_print(\"hi\");").size(),0,
   "no assert -> no devices");
  eq(RomUpdate.parseAssertDevices(null).size(),0,"null script");

  // --- fingerprint parsing ---
  String[] fp=RomUpdate.parseFingerprint(
   "google/oriole/oriole:15/AP4A.241205.013/20250101:user/release-keys");
  eq(fp[2],"oriole","fp device");eq(fp[3],"15","fp release");
  eq(fp[5],"20250101","fp incremental");
  eq(RomUpdate.parseFingerprint("not a fingerprint"),null,"fp garbage");
  eq(RomUpdate.parseFingerprint(null),null,"fp null");

  // --- device verdicts (wrong-device hard block input) ---
  eq(RomUpdate.deviceVerdict(in,"oriole","oriole"),
   RomUpdate.DEV_MATCH,"device match");
  RomUpdate.Info raven=RomUpdate.analyze("rr-raven.zip",
   Arrays.asList("payload.bin","payload_properties.txt"),
   META_FULL.replace("oriole","raven"),null,null,PAYLOAD_PROPS);
  eq(RomUpdate.deviceVerdict(raven,"oriole","oriole"),
   RomUpdate.DEV_MISMATCH,"raven zip on oriole = mismatch");
  RomUpdate.Info nodev=RomUpdate.analyze("rom.zip",
   Arrays.asList("payload.bin","payload_properties.txt"),
   "ota-type=AB\n",null,null,PAYLOAD_PROPS);
  eq(RomUpdate.deviceVerdict(nodev,"oriole","oriole"),
   RomUpdate.DEV_UNKNOWN,"no device info = unknown");

  // --- age verdicts ---
  String curFp="google/oriole/oriole:14/UP1A.231105.003/20231201:user/release-keys";
  eq(RomUpdate.ageVerdict(in,1701388800L,curFp),
   RomUpdate.AGE_NEWER,"newer by date");
  eq(RomUpdate.ageVerdict(in,1767225600L,curFp),
   RomUpdate.AGE_OLDER,"older by date");
  eq(RomUpdate.ageVerdict(in,1735689600L,curFp),
   RomUpdate.AGE_SAME,"same date");
  eq(RomUpdate.ageVerdict(in,0,in.fingerprint),
   RomUpdate.AGE_SAME,"same fingerprint");
  eq(RomUpdate.ageVerdict(nodev,1701388800L,curFp),
   RomUpdate.AGE_UNKNOWN,"no date = unknown, never guessed");

  // --- incremental OTA detection ---
  RomUpdate.Info inc=RomUpdate.analyze("ota-inc.zip",
   Arrays.asList("payload.bin","payload_properties.txt"),
   META_FULL+"pre-build="+curFp+"\n",null,null,PAYLOAD_PROPS);
  eq(inc.incrementalOta,true,"pre-build marks incremental");
  eq(inc.preBuild,curFp,"pre-build kept");

  // --- gapps hints ---
  RomUpdate.Info vanilla=RomUpdate.analyze("RR-oriole-vanilla.zip",
   Arrays.asList("payload.bin","payload_properties.txt"),
   META_FULL,null,null,PAYLOAD_PROPS);
  ok(vanilla.vanillaHint&&!vanilla.gappsHint,"vanilla filename");
  RomUpdate.Info gapps=RomUpdate.analyze("RR-oriole-GAPPS.zip",
   Arrays.asList("payload.bin","payload_properties.txt"),
   META_FULL,null,null,PAYLOAD_PROPS);
  ok(gapps.gappsHint&&!gapps.vanillaHint,"gapps filename");

  // --- payload offset parsing on a real synthetic zip ---
  ByteArrayOutputStream bos=new ByteArrayOutputStream();
  try(ZipOutputStream z=new ZipOutputStream(bos)){
   z.putNextEntry(new ZipEntry("payload_properties.txt"));
   z.write(PAYLOAD_PROPS.getBytes("UTF-8"));z.closeEntry();
   ZipEntry payload=new ZipEntry("payload.bin");
   payload.setMethod(ZipEntry.STORED);
   byte[] body=new byte[4096];Arrays.fill(body,(byte)7);
   CRC32 crc=new CRC32();crc.update(body);
   payload.setSize(body.length);payload.setCompressedSize(body.length);
   payload.setCrc(crc.getValue());
   z.putNextEntry(payload);z.write(body);z.closeEntry();
   z.putNextEntry(new ZipEntry("META-INF/com/android/metadata"));
   z.write(META_FULL.getBytes("UTF-8"));z.closeEntry();
  }
  byte[] zip=bos.toByteArray();
  long[] cd=RomUpdate.findCentralDir(zip,zip.length);
  ok(cd!=null,"central dir found");
  byte[] cdBytes=Arrays.copyOfRange(zip,(int)cd[0],(int)(cd[0]+cd[1]));
  long[] ent=RomUpdate.centralEntry(cdBytes,"payload.bin");
  ok(ent!=null,"payload central entry");
  eq(ent[1],4096L,"payload size");
  eq(ent[2],0L,"payload stored method");
  byte[] local=Arrays.copyOfRange(zip,(int)ent[0],(int)ent[0]+64);
  long dataOff=ent[0]+RomUpdate.localDataOffset(local);
  eq((int)zip[(int)dataOff],7,"offset points at payload data");
  eq(RomUpdate.centralEntry(cdBytes,"nope.bin"),null,"missing entry null");
  eq(RomUpdate.findCentralDir(new byte[10],10),null,"tiny tail null");

  // --- ZIP64 end records + central entry extra field ---
  // Synthetic tail: zip64 EOCD (56B) + locator (20B) + classic EOCD
  // with sentinel cd size/offset, pointing at cdOff=5000000000.
  byte[] tail=new byte[56+20+22];
  java.nio.ByteBuffer bb=java.nio.ByteBuffer.wrap(tail)
   .order(java.nio.ByteOrder.LITTLE_ENDIAN);
  bb.putInt(0,0x06064b50);bb.putLong(40,12345L);bb.putLong(48,5000000000L);
  bb.putInt(56,0x07064b50);bb.putLong(56+8,9000000000L-98);
  bb.putInt(76,0x06054b50);bb.putInt(76+12,0xFFFFFFFF);
  bb.putInt(76+16,0xFFFFFFFF);
  long[] zcd=RomUpdate.findCentralDir(tail,9000000000L);
  ok(zcd!=null,"zip64 central dir found");
  eq(zcd[0],5000000000L,"zip64 cd offset");
  eq(zcd[1],12345L,"zip64 cd size");
  // Central entry with sentinel sizes/offset + zip64 extra field.
  byte[] name="payload.bin".getBytes("UTF-8");
  byte[] cent=new byte[46+name.length+4+24];
  java.nio.ByteBuffer cb=java.nio.ByteBuffer.wrap(cent)
   .order(java.nio.ByteOrder.LITTLE_ENDIAN);
  cb.putInt(0,0x02014b50);cb.putShort(10,(short)0);
  cb.putInt(20,0xFFFFFFFF);cb.putInt(24,0xFFFFFFFF);
  cb.putShort(28,(short)name.length);cb.putShort(30,(short)28);
  cb.putInt(42,0xFFFFFFFF);
  System.arraycopy(name,0,cent,46,name.length);
  int ex=46+name.length;
  cb.putShort(ex,(short)0x0001);cb.putShort(ex+2,(short)24);
  cb.putLong(ex+4,6000000000L);cb.putLong(ex+12,6000000000L);
  cb.putLong(ex+20,7000000000L);
  long[] zent=RomUpdate.centralEntry(cent,"payload.bin");
  ok(zent!=null,"zip64 central entry");
  eq(zent[0],7000000000L,"zip64 local offset");
  eq(zent[1],6000000000L,"zip64 payload size");

  System.out.println("RomUpdateTest: "+pass+" passed, "+fail+" failed");
  if(fail>0)System.exit(1);
 }
}
