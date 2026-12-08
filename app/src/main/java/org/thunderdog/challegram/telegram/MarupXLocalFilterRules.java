package org.thunderdog.challegram.telegram;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
/** Standalone policy only: does not delete messages or change Telegram's block list. */
public final class MarupXLocalFilterRules {
  private final List<String> words = new ArrayList<>();
  private final Set<Long> users = new HashSet<>();
  public MarupXLocalFilterRules(Collection<String> words, Collection<Long> users) {
    if(words.size()>100||users.size()>1000)throw new IllegalArgumentException("Rule limit");
    for(String w:words) { if(w==null||w.length()>128)throw new IllegalArgumentException("Invalid word"); String n=normal(w).trim(); if(!n.isEmpty())this.words.add(n); }
    for(Long id:users) { if(id==null||id<=0)throw new IllegalArgumentException("Invalid user ID"); this.users.add(id); }
  }
  private static String normal(String s) {return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);}
  public boolean matches(String text, long userId) { if(userId>0&&users.contains(userId))return true; if(text==null)return false; String n=normal(text);for(String w:words)if(n.contains(w))return true;return false; }
}
