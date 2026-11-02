import com.farika.soundflow.StreamPolicy;
public class StreamPolicyTest {
 private static int n;private static void check(boolean b){if(!b)throw new AssertionError("Case "+(n+1));n++;}
 public static void main(String[] args){
  check(StreamPolicy.supported("ctr-encrypted-hls","audio/mp4"));check(StreamPolicy.supported("ctr-encrypted-hls","audio/mp4; codecs=\"mp4a.40.2\""));
  check(!StreamPolicy.supported("cbc-encrypted-hls","audio/mp4"));check(!StreamPolicy.supported("arbitrary","audio/mpeg"));check(!StreamPolicy.supported("progressive","application/vnd.apple.mpegurl"));
  check(StreamPolicy.supported("hls","application/vnd.apple.mpegurl"));check(StreamPolicy.supported("hls","audio/mpeg"));check(StreamPolicy.supported("progressive","audio/ogg"));check(!StreamPolicy.supported("ctr-encrypted-hls","audio/ogg"));check(!StreamPolicy.supported("hls",null));
  check(StreamPolicy.rank("ctr-encrypted-hls","audio/mp4","sq",false)<StreamPolicy.rank("progressive","audio/mpeg","hq",false));
  check(StreamPolicy.rank("ctr-encrypted-hls","audio/mp4","sq",true)<StreamPolicy.rank("hls","audio/mp4","sq",false));
  check(StreamPolicy.rank("ctr-encrypted-hls","audio/mp4","sq",false)>StreamPolicy.rank("ctr-encrypted-hls","application/vnd.apple.mpegurl","hq",false));
  check(StreamPolicy.tokenValid("TEST_ONLY_NOT_A_REAL_TOKEN"));check(!StreamPolicy.tokenValid("short"));check(!StreamPolicy.tokenValid("TEST\r\nTOKEN"));check(!StreamPolicy.tokenValid("TEST TOKEN"));check(!StreamPolicy.tokenValid(null));check(!StreamPolicy.tokenValid("НЕ_ТОКЕН_ТЕСТ"));check(!StreamPolicy.tokenValid(new String(new char[16385]).replace('\0','A')));
  check(StreamPolicy.rank("hls","audio/mp4","sq",false)>StreamPolicy.rank("ctr-encrypted-hls","audio/mp4","hq",false));
  check(StreamPolicy.rank("ctr-encrypted-hls","audio/mp4","sq",false)>StreamPolicy.rank("progressive","audio/mpeg","hq",true));
  check(StreamPolicy.preview(true,"ALLOW",30000,180000));check(StreamPolicy.preview(false,"SNIP",30000,30000));
  check(StreamPolicy.preview(false,"ALLOW",30000,180000));check(!StreamPolicy.preview(false,"ALLOW",178000,180000));
  check(!StreamPolicy.preview(false,"ALLOW",0,180000));check(!StreamPolicy.preview(false,"ALLOW",30000,0));
  check(StreamPolicy.rank("ctr-encrypted-hls","audio/mp4","sq",false,true)<StreamPolicy.rank("progressive","audio/mpeg","hq",false,true));
  check(StreamPolicy.rank("ctr-encrypted-hls","audio/mp4","sq",true,true)<StreamPolicy.rank("hls","audio/mp4","sq",false,true));
  check(StreamPolicy.rank("hls","application/vnd.apple.mpegurl","sq",false)>StreamPolicy.rank("ctr-encrypted-hls","audio/mp4","hq",false));
  System.out.println("StreamPolicy: "+n+" checks passed; no network or real tokens used");
 }
}
