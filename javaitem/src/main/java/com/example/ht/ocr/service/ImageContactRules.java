package com.example.ht.ocr.service;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import org.springframework.util.DigestUtils;

/** Image contact rules shared by moving and transfer; Python only recognizes text and QR. */
public final class ImageContactRules {
 private ImageContactRules() { }
 public static final List<String> DEFAULT_RULES=Collections.unmodifiableList(Arrays.asList(
  "(?i)(?:微\\s*信\\s*号?|w\\s*x|v\\s*x|weixin|wechat|微)\\s*[:：=\\-—_\\s]*[a-z][a-z0-9_-]{5,19}",
  "(?i)(?:电\\s*话|手\\s*机\\s*号?|联\\s*系\\s*电\\s*话|联\\s*系\\s*我|phone|tel|mobile|call|whatsapp)\\s*[:：=\\-—_\\s]*(?:\\+?86[-\\s]?)?1[3-9]\\d{9}",
  "(?i)(?:Q\\s*Q\\s*号?|企\\s*鹅)\\s*[:：=\\-—_\\s]*[1-9]\\d{4,11}",
  "(?<!\\d)1[3-9]\\d{9}(?!\\d)",
  // Python re uses Unicode whitespace/digits; keep that coverage as well as Java's existing rules.
  "(?iU)(?:微信|wechat|weixin|wx|vx|微)[:：\\s]*([a-z][a-z0-9_-]{5,19})",
  "(?iU)(?:电话|手机|tel|phone|mobile|联系电话)[:：\\s]*((?:\\+?86[- ]?)?1[3-9]\\d{9})",
  "(?iU)(?:qq|企鹅)[:：\\s]*([1-9]\\d{4,11})",
  "(?U)(?<!\\d)(1[3-9]\\d{9})(?!\\d)"));
 private static final Rules DEFAULTS=new Rules(compileDefaults());
 private static List<Pattern> compileDefaults() {
  List<Pattern> result=new ArrayList<>();for(String rule:DEFAULT_RULES)result.add(Pattern.compile(rule));return result;
 }
 public static Rules defaults() {return DEFAULTS;}
 public static boolean hasContactText(String text) {return DEFAULTS.hasContactText(text);}
 public static final class Rules {
  private final List<Pattern> patterns;
  private final String cachePrefix;
  public Rules(List<Pattern> patterns) {
   this.patterns=Collections.unmodifiableList(new ArrayList<>(patterns));
   StringBuilder version=new StringBuilder();
   for(Pattern p:patterns)version.append(p.pattern().length()).append(':').append(p.pattern()).append(':').append(p.flags()).append(';');
   cachePrefix="image-contact:v3:"+DigestUtils.md5DigestAsHex(version.toString().getBytes(StandardCharsets.UTF_8))+":";
  }
  public String getCachePrefix() {return cachePrefix;}
  public boolean hasContactText(String text) {
   if(text==null)return false;
   for(Pattern p:patterns)if(p.matcher(text).find())return true;
   return false;
  }
  public List<String> matchedText(String text) {
   Set<String> found=new LinkedHashSet<>();
   if(text!=null)for(Pattern p:patterns){Matcher m=p.matcher(text);while(m.find())if(!m.group().isEmpty())found.add(m.group());}
   return new ArrayList<>(found);
  }
 }
}
