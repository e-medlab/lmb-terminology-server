package org.termx.core.utils;

import org.termx.core.ApiError;
import java.util.regex.Pattern;

/**
 * List queries sort a per-language json object by the requested language ({@code names ->> 'et'}). A json key cannot be
 * a bind parameter in an order-by expression, so the language is written into the sql. Only a language tag may get
 * there: anything else would be executed as sql.
 */
public final class LangTagUtil {
  private static final Pattern LANG_TAG = Pattern.compile("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*");

  private LangTagUtil() {
  }

  public static boolean isLangTag(String lang) {
    return lang != null && LANG_TAG.matcher(lang).matches();
  }

  /**
   * Returns the language for use in sql, or refuses the request (400). Refusing instead of ignoring it tells the caller
   * the value was rejected, not that the query failed.
   */
  public static String requireLangTag(String lang) {
    if (!isLangTag(lang)) {
      throw ApiError.TC119.toApiException();
    }
    return lang;
  }
}
