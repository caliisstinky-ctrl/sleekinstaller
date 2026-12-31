package com.sleekinstallerreborn.app;
// Plain-main tests for VersionCompare (no Android, no JUnit needed):
//   javac -encoding UTF-8 -d /tmp/vct src/com/sleekinstallerreborn/app/VersionCompare.java \
//         tests/VersionCompareTest.java
//   java -cp /tmp/vct com.sleekinstallerreborn.app.VersionCompareTest
// Kind: 0 new, 1 update, 2 reinstall, 3 downgrade.
public class VersionCompareTest{
 static int fails=0,total=0;
 static void kind(int want,long nc,String nn,long ic,String in,String label){
  total++;int got=VersionCompare.kind(nc,nn,ic,in);
  if(got!=want){fails++;System.out.println("FAIL "+label+": want "+want
   +" got "+got+"  new="+nn+"("+nc+") installed="+in+"("+ic+")");}
 }
 static void cmp(int want,String a,String b){
  total++;int got=Integer.signum(VersionCompare.compareNames(a,b));
  if(got!=want){fails++;System.out.println("FAIL compare "+a+" vs "+b
   +": want "+want+" got "+got);}
 }
 static void eq(String want,String got,String label){
  total++;if(!want.equals(got)){fails++;
   System.out.println("FAIL "+label+": want "+want+" got "+got);}
 }
 public static void main(String[] args){
  // The screenshot case: identical name+code is Reinstall, not Update.
  kind(2,350,"3.5.0",350,"3.5.0","same name+code reinstall");
  // New install.
  kind(0,350,"3.5.0",-1,"","not installed");
  // Code decides when codes differ, whatever the names say.
  kind(1,351,"3.5.1",350,"3.5.0","code newer update");
  kind(1,351,"3.4.0",350,"3.5.0","code newer, name older: still update");
  kind(3,344,"3.4.4",350,"3.5.0","code older downgrade");
  kind(3,344,"9.9.9",350,"3.5.0","code older, name newer: still downgrade");
  // Name-only bumps with equal code (the v3.5.0 gap).
  kind(1,100,"1.3",100,"1.2","name newer, code equal: update");
  kind(1,100,"1.10.0",100,"1.9.9","1.10 > 1.9 name update");
  kind(3,100,"1.2",100,"1.3","name older, code equal: downgrade label");
  kind(2,100,"1.2.0",100,"1.2","trailing .0 is same");
  kind(2,100,"v1.2",100,"1.2","leading v is same");
  kind(1,100,"1.2",100,"1.2-beta","release over prerelease, same code");
  kind(2,100,"1.2+build5",100,"1.2+build9","build metadata ignored");
  kind(2,100,"banana",100,"apple","unparseable names: reinstall, no guess");
  kind(2,100,"?",100,"1.2","unknown name: reinstall");
  // Unreadable/zero code falls back to the name.
  kind(1,0,"2.0",100,"1.0","new code unreadable, name newer");
  kind(3,0,"1.0",100,"2.0","new code unreadable, name older");
  kind(2,0,"1.0",0,"1.0","both codes zero, same name");
  // longVersionCode packing: major in the high 32 bits.
  long major1minor5=(1L<<32)|5, major0minor999=999;
  kind(1,major1minor5,"2.0",major0minor999,"1.0","major bump beats minor 999");
  kind(3,major0minor999,"1.0",major1minor5,"2.0","major drop is downgrade");
  eq("350",VersionCompare.fmtCode(350),"fmt plain code");
  eq("5 (major 1)",VersionCompare.fmtCode(major1minor5),"fmt packed code");
  // codeDowngrade is strictly what Android blocks.
  total++;if(VersionCompare.codeDowngrade(100,100)){fails++;
   System.out.println("FAIL same code must not be codeDowngrade");}
  total++;if(!VersionCompare.codeDowngrade(99,100)){fails++;
   System.out.println("FAIL lower code must be codeDowngrade");}
  // Name comparison details.
  cmp(1,"1.10","1.9");cmp(-1,"1.9","1.10");cmp(0,"3.5","3.5.0");
  cmp(1,"2.0","1.999.999");cmp(-1,"1.2-rc1","1.2");
  cmp(-1,"1.2-rc1","1.2-rc2");cmp(-1,"1.2-alpha","1.2-beta");
  cmp(-1,"1.2a","1.2b");cmp(1,"1.2","1.2a");cmp(0,"2024.01","2024.1");
  cmp(0,"","1.0");cmp(0,null,"1.0");cmp(0,"1.x","1.0");
  System.out.println((fails==0?"ALL PASS":"FAILURES")+" — "
   +(total-fails)+"/"+total+" checks");
  if(fails>0)System.exit(1);
 }
}
