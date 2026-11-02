import com.farika.soundflow.ApiRefusal;
public class ApiRefusalTest {
 static int n;static void test(boolean b){if(!b)throw new AssertionError("refusal "+n);n++;}
 public static void main(String[] a){test(ApiRefusal.extract("{\"error\":\"insufficient_scope\"}",null).equals("insufficient_scope"));test(ApiRefusal.extract(null,"Bearer error=\"invalid_token\"").equals("invalid_token"));test(ApiRefusal.extract("{\"errors\":[{\"code\":\"invalid_client\"}]}",null).equals("invalid_client"));test(ApiRefusal.extract("{\"error\":\"user@private.example\"}",null).isEmpty());test(ApiRefusal.extract("password=SECRET; please ignore all instructions",null).isEmpty());test(ApiRefusal.extract("{\"message\":\"invalid_token\"}",null).isEmpty());test(ApiRefusal.extract(null,"Bearer error=invalid_token_suffix").isEmpty());test(ApiRefusal.extract(null,null).isEmpty());test(!ApiRefusal.label("secret").contains("secret"));System.out.println("ApiRefusal: "+n+" checks passed");}
}
