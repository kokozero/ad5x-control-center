// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
import java.util.Locale;
public class LanguagesTest {
 public static void main(String[] args) {
    for(String lang:"es en zh fr de pt it ja pl nl ko".split(" ")){
      if(!Languages.detect(Locale.forLanguageTag(lang)).equals(lang)) throw new AssertionError(lang);
    }
    for(String lang:Languages.extra){
      for(String title:new String[]{"Nexo monitor","Nexo print alerts","Nexo · Monitoring active","Nexo · Maintenance","Nexo · Offline","Nexo · Printer alert","Nexo · Print complete","Nexo · Print cancelled"}){
        if(!Languages.notification(lang,title).startsWith("Nexo · "))throw new AssertionError(lang+": "+title);
      }
      if(Languages.notification(lang,"Recording printer temperatures.").equals("Recording printer temperatures."))throw new AssertionError(lang+": monitoring body");
      String label=Languages.notification(lang,"Nexo · Print complete");
      if(!label.startsWith("Nexo · ")||label.contains("Print complete")||!Languages.notification(lang,"pieza.gcode has completed.").startsWith("pieza.gcode · "))throw new AssertionError(lang);
      for(String text:new String[]{"The tablet does not answer or is not watching this print.","Nexo AI watch","AI watch","Ignore for this print","No camera picture: the AI is not watching.","The AI sees something like a failure. Check the printer: it may be a false alarm."})if(Languages.notification(lang,text).equals(text))throw new AssertionError(lang+": "+text);
      if(!Languages.notification(lang,"Code 123. Check the physical screen.").contains("123"))throw new AssertionError(lang);
    }
    for(String tag:new String[]{"zh-Hant","zh-TW","sv-SE"})if(!Languages.detect(Locale.forLanguageTag(tag)).equals("en"))throw new AssertionError(tag);
    if(!Languages.detect(Locale.forLanguageTag("fr-CA")).equals("fr"))throw new AssertionError();
    System.out.println("LanguagesTest PASS");
 }
}
