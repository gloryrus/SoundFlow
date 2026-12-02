package com.farika.soundflow;
import java.util.regex.*;
/** Extract only enumerated protocol error codes. Never expose arbitrary response content. */
public final class ApiRefusal {
 private static final String CODES="invalid_token|invalid_client|insufficient_scope|access_denied|rate_limit_exceeded";
 private static final Pattern JSON=Pattern.compile("\"(?:error|error_code|code)\"\\s*:\\s*\"("+CODES+")\"",Pattern.CASE_INSENSITIVE);
 private static final Pattern AUTH=Pattern.compile("\\berror\\s*=\\s*\"?("+CODES+")(?:\"|,|\\s|$)",Pattern.CASE_INSENSITIVE);
 public static String extract(String body,String auth){Matcher m=JSON.matcher(body==null?"":body);if(m.find())return m.group(1).toLowerCase(java.util.Locale.ROOT);m=AUTH.matcher(auth==null?"":auth);return m.find()?m.group(1).toLowerCase(java.util.Locale.ROOT):"";}
 public static String label(String code){switch(code){case "invalid_token":return L10n.t("Сервис сообщил о недействительной сессии","Service reported an invalid session");case "invalid_client":return L10n.t("Сервис отклонил авторизацию приложения","Service rejected app authorization");case "insufficient_scope":return L10n.t("Сервис сообщил о недостаточных правах сессии","Service reported insufficient session permissions");case "access_denied":return L10n.t("Сервис сообщил об отказе в доступе","Service reported access denied");case "rate_limit_exceeded":return L10n.t("Сервис сообщил о превышении частоты запросов","Service reported rate limit exceeded");default:return L10n.t("Точная причина отказа сервисом не сообщена","Exact refusal reason was not provided by the service");}}
}
