package com.ipvio.stream

// T-647: loading sign of movies and episodes (PlayerLoadSign). T-652: plain sentences instead of numbers.
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT647. Called once at app start (see Lang.kt). */
fun loadT647Texts() {
    I18nCore.load(DictT647)
}

internal const val LOAD_CONNECTING = "Verbindung zum Server wird aufgebaut"
internal const val LOAD_PREPARING = "Video wird vorbereitet …"
/** Translated in DictA and its companions. */
internal const val LOAD_RUNNING = "Wird geladen …"
internal const val LOAD_SILENT = "Der Server braucht länger für die Antwort …"
internal const val LOAD_FROM_START = "Der Server lädt den Titel von vorn"

/** The texts of a running new attempt ("Connection stalled – trying again"); a final error is none. */
internal fun isRetryText(msg: String?): Boolean = msg != null && msg.contains("neuer Versuch")

val DictT647 = """
Verbindung zum Server wird aufgebaut¦Connecting to the server¦Sunucuya bağlanılıyor¦Povezivanje sa serverom¦Povezivanje s poslužiteljem¦Povezivanje na server¦Conectando con el servidor¦Connexion au serveur¦Connessione al server¦Verbinden met de server¦جارٍ الاتصال بالخادم¦Łączenie z serwerem¦正在连接服务器¦Conectando ao servidor¦מתחבר לשרת¦З’єднання із сервером
Der Server lädt den Titel von vorn¦The server loads the title from the start¦Sunucu içeriği baştan yüklüyor¦Server učitava naslov od početka¦Poslužitelj učitava naslov od početka¦Server učitava naslov iz početka¦El servidor carga el título desde el principio¦Le serveur charge le titre depuis le début¦Il server carica il titolo dall’inizio¦De server laadt de titel vanaf het begin¦يحمّل الخادم العنوان من البداية¦Serwer ładuje tytuł od początku¦服务器正在从头加载¦O servidor carrega o título desde o início¦השרת טוען את התוכן מההתחלה¦Сервер завантажує відео з початку
Video wird vorbereitet …¦Preparing the video …¦Video hazırlanıyor …¦Priprema videa …¦Priprema videozapisa …¦Priprema video-snimka …¦Preparando el vídeo …¦Préparation de la vidéo …¦Preparazione del video …¦Video wordt voorbereid …¦جارٍ تحضير الفيديو …¦Przygotowywanie filmu …¦正在准备视频…¦Preparando o vídeo …¦מכין את הווידאו …¦Підготовка відео …
Der Server braucht länger für die Antwort …¦The server is taking longer to respond …¦Sunucunun yanıt vermesi uzun sürüyor …¦Serveru treba više vremena za odgovor …¦Poslužitelju treba više vremena za odgovor …¦Serveru treba više vremena da odgovori …¦El servidor tarda en responder …¦Le serveur met du temps à répondre …¦Il server impiega più tempo a rispondere …¦De server doet er langer over om te antwoorden …¦يستغرق الخادم وقتًا أطول للرد …¦Serwer potrzebuje więcej czasu na odpowiedź …¦服务器响应较慢…¦O servidor está demorando para responder …¦לשרת לוקח זמן להגיב …¦Сервер довго не відповідає …
"""
