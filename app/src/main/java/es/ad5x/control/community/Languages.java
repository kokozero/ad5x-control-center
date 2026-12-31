// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;
final class Languages {
 static final java.util.List<String> extra=java.util.Arrays.asList("fr","de","pt","it","ja","pl","nl","ko");
 static String valid(String code){
    return "es".equals(code)||"zh".equals(code)||extra.contains(code)?code:"en";
 }
 static String detect(java.util.Locale locale){
    if("zh".equals(locale.getLanguage()) && ("Hant".equals(locale.getScript()) ||
       (locale.getScript().isEmpty() && java.util.Arrays.asList("TW","HK","MO").contains(locale.getCountry()))))return "en";
    return valid(locale.getLanguage());
 }
 // Share, stop, maintenance, cancelled, alert, offline, finished, due,
 // active, temperatures, alerts, no data, error, missing app, bug, idea
 private static final String[][] messages={
  {
    "Partager l’appli",
    "Arrêter le suivi",
    "Entretien",
    "Annulée",
    "Alerte imprimante",
    "Hors ligne",
    "Terminée",
    "Entretien requis",
    "Suivi actif",
    "Enregistrement des températures en arrière-plan.",
    "Alertes d’impression",
    "Aucune donnée reçue. Vérifiez l’imprimante.",
    "Erreur signalée. Vérifiez l’écran de l’imprimante.",
    "Aucune application compatible",
    "Étapes / Résultat attendu / Résultat obtenu",
    "Suggestion / Utilité"
  },
  {
    "App teilen",
    "Überwachung stoppen",
    "Wartung",
    "Abgebrochen",
    "Druckerwarnung",
    "Offline",
    "Fertig",
    "Wartung fällig",
    "Überwachung aktiv",
    "Temperaturaufzeichnung im Hintergrund.",
    "Druckmeldungen",
    "Keine Daten. Drucker prüfen.",
    "Fehler gemeldet. Druckerdisplay prüfen.",
    "Keine passende App",
    "Schritte / Erwartet / Tatsächlich",
    "Vorschlag / Nutzen"
  },
  {
    "Compartilhar app",
    "Parar monitor",
    "Manutenção",
    "Cancelada",
    "Aviso da impressora",
    "Sem conexão",
    "Concluída",
    "Manutenção pendente",
    "Monitorização ativa",
    "Registo de temperaturas em segundo plano.",
    "Alertas de impressão",
    "Sem dados. Verifique a impressora.",
    "Erro. Verifique o ecrã da impressora.",
    "Sem aplicação compatível",
    "Passos / Resultado esperado / Resultado obtido",
    "Sugestão / Benefícios"
  },
  {
    "Condividi app",
    "Ferma monitor",
    "Manutenzione",
    "Annullata",
    "Avviso stampante",
    "Offline",
    "Completata",
    "Manutenzione necessaria",
    "Monitoraggio attivo",
    "Temperature registrate in background.",
    "Avvisi di stampa",
    "Nessun dato. Verifica la stampante.",
    "Errore. Verifica il display della stampante.",
    "Nessuna app compatibile",
    "Passaggi / Risultato atteso / Risultato effettivo",
    "Proposta / Vantaggi"
  },
  {
    "アプリを共有",
    "監視停止",
    "メンテナンス",
    "中止済み",
    "プリンター警告：",
    "オフライン",
    "完了",
    "要メンテナンス",
    "監視中",
    "バックグラウンドで温度を記録中。",
    "印刷通知",
    "データなし。本体を確認。",
    "エラー。本体画面を確認。",
    "対応アプリなし",
    "再現手順 / 期待する結果 / 実際の結果",
    "提案 / 利点"
  },
  {
    "Udostępnij aplikację",
    "Wyłącz podgląd",
    "Konserwacja",
    "Anulowano",
    "Alert drukarki",
    "Brak połączenia",
    "Zakończono",
    "Czas na konserwację",
    "Monitoring aktywny",
    "Rejestracja temperatur w tle.",
    "Powiadomienia druku",
    "Brak danych. Sprawdź drukarkę.",
    "Błąd. Sprawdź ekran drukarki.",
    "Brak zgodnej aplikacji",
    "Kroki / Oczekiwany wynik / Faktyczny wynik",
    "Pomysł / Korzyści"
  },
  {
    "App delen",
    "Bewaking stoppen",
    "Onderhoud",
    "Geannuleerd",
    "Printerwaarschuwing",
    "Offline",
    "Voltooid",
    "Onderhoud nodig",
    "Bewaking actief",
    "Temperaturen op de achtergrond vastleggen.",
    "Printmeldingen",
    "Geen gegevens. Controleer printer.",
    "Fout. Controleer printerdisplay.",
    "Geen geschikte app",
    "Stappen / Verwacht / Werkelijk",
    "Idee / Voordelen"
  },
  {
    "앱 공유",
    "모니터링 중지",
    "유지보수",
    "취소됨",
    "프린터 경고",
    "연결 끊김",
    "완료",
    "점검 필요",
    "모니터링 중",
    "백그라운드 온도 기록 중",
    "인쇄 알림",
    "데이터 없음. 프린터 확인.",
    "오류. 프린터 화면 확인.",
    "호환 앱 없음",
    "재현 단계 / 예상 결과 / 실제 결과",
    "제안 / 장점"
  }
};
 static String get(String lang,int index,String fallback){
   int i=extra.indexOf(lang);
   return i<0?fallback:messages[i][index];
 }
 static String notification(String lang,String text){
    int i=extra.indexOf(lang);
    if(i<0)return text;
    String[] m=messages[i];
    switch(text){
      case "Nexo monitor": return "Nexo · "+m[8];
      case "Keeps local printer monitoring visible.":
      case "Recording temperatures in the background.":
      case "Recording printer temperatures.":return m[9];
      case "Nexo print alerts":return "Nexo · "+m[10];
      case "Completion, cancellation, errors and lost connection during a print.":return m[6]+" · "+m[3]+" · "+m[4]+" · "+m[5];
      case "Nexo · Monitoring active":return "Nexo · "+m[8];
      case "Stop monitor":return m[1];
      case "Nexo · Maintenance":return "Nexo · "+m[2];
      case "Nexo · Offline":return "Nexo · "+m[5];
      case "Nexo · Printer alert":return "Nexo · "+m[4];
      case "Nexo · Print complete":return "Nexo · "+m[6];
      case "Nexo · Print cancelled":return "Nexo · "+m[3];
      case "No print data is being received. Check the printer.":return m[11];
      case "The printer reported an error.":return m[12];
      case "The configured interval has been reached. See Workshop → Maintenance.":return m[7];
    }
    for(String suffix:new String[]{" has completed."," was cancelled."}){
      if(text.endsWith(suffix)){
        String name=text.substring(0,text.length()-suffix.length());
        return ("Your job".equals(name)?"Nexo":name)+" · "+m[suffix.startsWith(" has")?6:3];
      }
    }
    if(text.startsWith("Code ")&&text.endsWith(". Check the physical screen."))return m[12]+" "+text.substring(5,text.length()-". Check the physical screen.".length());
    return text;
 }
}
