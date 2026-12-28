package com.ipvio.stream

// T-648: refused connection of a playing movie or episode (PlayerLoadSign). "%1" is filled in after the translation.
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT648. Called once at app start (see Lang.kt). */
fun loadT648Texts() {
    I18nCore.load(DictT648)
}

internal const val GATE_REFUSED = "Der Anbieter lehnt die Verbindung ab – nächster Versuch in %1 s"
internal const val GATE_PAUSE = "Kurze Pause für den Anbieter – weiter in %1 s"

val DictT648 = """
Der Anbieter lehnt die Verbindung ab – nächster Versuch in %1 s¦The provider refuses the connection – next try in %1 s¦Sağlayıcı bağlantıyı reddediyor – sonraki deneme %1 sn içinde¦Provajder odbija vezu – sljedeći pokušaj za %1 s¦Pružatelj odbija vezu – sljedeći pokušaj za %1 s¦Provajder odbija vezu – sledeći pokušaj za %1 s¦El proveedor rechaza la conexión: próximo intento en %1 s¦Le fournisseur refuse la connexion – prochain essai dans %1 s¦Il fornitore rifiuta la connessione – prossimo tentativo tra %1 s¦De aanbieder weigert de verbinding – volgende poging over %1 s¦يرفض المزوّد الاتصال – المحاولة التالية خلال %1 ث¦Dostawca odrzuca połączenie – następna próba za %1 s¦提供商拒绝连接 – %1 秒后重试¦O fornecedor recusa a ligação – próxima tentativa em %1 s¦הספק מסרב לחיבור – ניסיון הבא בעוד %1 שנ׳¦Провайдер відхиляє з’єднання – наступна спроба через %1 с
Kurze Pause für den Anbieter – weiter in %1 s¦Short pause for the provider – goes on in %1 s¦Sağlayıcı için kısa ara – %1 sn sonra devam¦Kratka pauza za provajdera – nastavak za %1 s¦Kratka stanka za pružatelja – nastavak za %1 s¦Kratka pauza za provajdera – nastavak za %1 s¦Pausa breve para el proveedor: sigue en %1 s¦Courte pause pour le fournisseur – reprise dans %1 s¦Breve pausa per il fornitore – riprende tra %1 s¦Korte pauze voor de aanbieder – verder over %1 s¦توقف قصير من أجل المزوّد – المتابعة خلال %1 ث¦Krótka przerwa dla dostawcy – dalej za %1 s¦为提供商稍作停顿 – %1 秒后继续¦Pausa curta para o fornecedor – continua em %1 s¦הפסקה קצרה עבור הספק – ממשיך בעוד %1 שנ׳¦Коротка пауза для провайдера – далі через %1 с
"""
