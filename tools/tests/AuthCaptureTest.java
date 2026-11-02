import com.farika.soundflow.AuthCapture;
import java.util.*;
public class AuthCaptureTest {
 private static int checks;
 private static void check(boolean b){checks++;if(!b)throw new AssertionError("Case "+checks);}
 public static void main(String[] args){
  check(AuthCapture.api("https://api-v2.soundcloud.com/me"));
  check(AuthCapture.api("https://api.soundcloud.com:443/me"));
  check(!AuthCapture.api("https://api-v2.soundcloud.com.evil.test/me"));
  check(!AuthCapture.api("http://api-v2.soundcloud.com/me"));
  check(!AuthCapture.api("https://user@api-v2.soundcloud.com/me"));
  check(!AuthCapture.api("https://api-v2.soundcloud.com:8443/me"));
  check(!AuthCapture.api("https://soundcloud.com/me"));
  check(!AuthCapture.site(null));
  check(AuthCapture.site("https://secure.soundcloud.com/signin"));
  check(AuthCapture.authorization("OAuth TEST_ONLY_NOT_A_REAL_TOKEN").equals("OAuth TEST_ONLY_NOT_A_REAL_TOKEN"));
  check(AuthCapture.authorization("bearer TEST_ONLY_NOT_A_REAL_TOKEN").equals("Bearer TEST_ONLY_NOT_A_REAL_TOKEN"));
  check(AuthCapture.authorization("Basic TEST_ONLY_NOT_A_REAL_TOKEN").isEmpty());
  check(AuthCapture.authorization("OAuth abc").isEmpty());
  check(AuthCapture.authorization("OAuth TEST_ONLY\r\nHEADER").isEmpty());
  check(AuthCapture.authorization("OAuth TEST ONLY NOT REAL").isEmpty());
  check(AuthCapture.cookie("x=other; oauth_token=TEST_ONLY_NOT_A_REAL_TOKEN; y=z").equals("OAuth TEST_ONLY_NOT_A_REAL_TOKEN"));
  check(AuthCapture.cookie("oauth_token=TEST%2BONLY%2BNOT%2BREAL").equals("OAuth TEST+ONLY+NOT+REAL"));
  check(AuthCapture.cookie("oauth_token=TEST%0D%0AONLY").isEmpty());
  check(AuthCapture.cookie("other=TEST_ONLY_NOT_REAL").isEmpty());
  check(AuthCapture.header(Collections.singletonMap("authorization","Bearer TEST_ONLY_NOT_A_REAL_TOKEN")).startsWith("Bearer "));
  check(AuthCapture.client("https://api-v2.soundcloud.com/me?client_id=TEST_ONLY_PUBLIC_CLIENT").equals("TEST_ONLY_PUBLIC_CLIENT"));
  check(AuthCapture.client("https://evil.test/me?client_id=TEST_ONLY_PUBLIC_CLIENT").isEmpty());
  check(AuthCapture.client("https://api-v2.soundcloud.com/me?client_id=%0Ainvalid").isEmpty());
  check(AuthCapture.challenge("https://geo.captcha-delivery.com/captcha/?id=test"));check(!AuthCapture.challenge("https://captcha-delivery.com.evil.test/"));check(!AuthCapture.challenge("http://geo.captcha-delivery.com/"));check(!AuthCapture.challenge("https://geo.captcha-delivery.com@evil.test/"));check(!AuthCapture.challenge("https://geo.captcha-delivery.com:444/"));
  System.out.println("AuthCapture: "+checks+" checks passed; no network used");
 }
}
