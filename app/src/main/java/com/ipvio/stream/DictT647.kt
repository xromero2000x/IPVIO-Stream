package com.ipvio.stream

// T-647: loading sign of movies and episodes (PlayerLoadSign). "%1" and "%2" are filled in after the translation.
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT647. Called once at app start (see Lang.kt). */
fun loadT647Texts() {
    I18nCore.load(DictT647)
}

internal const val LOAD_CONNECTING = "Verbindung zum Server wird aufgebaut"
internal const val LOAD_AMOUNT = "%1 MB empfangen"
internal const val LOAD_SPEED = "%1 MB, %2 MB/s"
internal const val LOAD_SILENT = "Seit %1 s keine Daten"
internal const val LOAD_FROM_START = "Der Server lädt den Titel von vorn"

/** The texts of a running new attempt ("Connection stalled – trying again"); a final error is none. */
internal fun isRetryText(msg: String?): Boolean = msg != null && msg.contains("neuer Versuch")

val DictT647 = """
Verbindung zum Server wird aufgebaut¦Connecting to the server¦Sunucuya bağlanılıyor¦Povezivanje sa serverom¦Povezivanje s poslužiteljem¦Povezivanje na server¦Conectando con el servidor¦Connexion au serveur¦Connessione al server¦Verbinden met de server¦جارٍ الاتصال بالخادم¦Łączenie z serwerem¦正在连接服务器¦Conectando ao servidor¦מתחבר לשרת¦З’єднання із сервером
%1 MB empfangen¦%1 MB received¦%1 MB alındı¦Primljeno %1 MB¦Primljeno: %1 MB¦Preuzeto %1 MB¦%1 MB recibidos¦%1 Mo reçus¦%1 MB ricevuti¦%1 MB ontvangen¦تم استلام %1 MB¦Odebrano %1 MB¦已接收 %1 MB¦%1 MB recebidos¦התקבלו %1 MB¦Отримано %1 МБ
%1 MB, %2 MB/s¦%1 MB · %2 MB/s¦%1 MB · %2 MB/sn¦%1 MB · %2 MB/s¦%1 MB · %2 MB/s¦%1 MB · %2 MB/s¦%1 MB · %2 MB/s¦%1 Mo · %2 Mo/s¦%1 MB · %2 MB/s¦%1 MB · %2 MB/s¦%1 MB · %2 MB/s¦%1 MB · %2 MB/s¦%1 MB · %2 MB/s¦%1 MB · %2 MB/s¦%1 MB · %2 MB/s¦%1 МБ · %2 МБ/с
Seit %1 s keine Daten¦No data for %1 s¦%1 sn boyunca veri yok¦Nema podataka već %1 s¦Bez podataka već %1 s¦Nema podataka %1 s¦Sin datos desde hace %1 s¦Aucune donnée depuis %1 s¦Nessun dato da %1 s¦Al %1 s geen gegevens¦لا بيانات منذ %1 ث¦Brak danych od %1 s¦已有 %1 秒没有数据¦Sem dados há %1 s¦אין נתונים כבר %1 שנ׳¦Немає даних уже %1 с
Der Server lädt den Titel von vorn¦The server loads the title from the start¦Sunucu içeriği baştan yüklüyor¦Server učitava naslov od početka¦Poslužitelj učitava naslov od početka¦Server učitava naslov iz početka¦El servidor carga el título desde el principio¦Le serveur charge le titre depuis le début¦Il server carica il titolo dall’inizio¦De server laadt de titel vanaf het begin¦يحمّل الخادم العنوان من البداية¦Serwer ładuje tytuł od początku¦服务器正在从头加载¦O servidor carrega o título desde o início¦השרת טוען את התוכן מההתחלה¦Сервер завантажує відео з початку
"""
