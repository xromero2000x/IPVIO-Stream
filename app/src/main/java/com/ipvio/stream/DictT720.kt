package com.ipvio.stream

// T-720: a channel stops again and again in the version the viewer picked (PlayerScreen).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT720. Called once at app start (see Lang.kt). */
fun loadT720Texts() {
    I18nCore.load(DictT720)
}

internal const val LINE_SMALLER = "Die Verbindung reicht für diese Qualität nicht. Im Menü des Players gibt es eine kleinere Qualität."

val DictT720 = """
Die Verbindung reicht für diese Qualität nicht. Im Menü des Players gibt es eine kleinere Qualität.¦The connection is not enough for this quality. The player menu has a smaller quality.¦Bağlantı bu kalite için yeterli değil. Oynatıcı menüsünde daha düşük bir kalite var.¦Veza nije dovoljna za ovaj kvalitet. U meniju playera postoji manji kvalitet.¦Veza nije dovoljna za ovu kvalitetu. U izborniku playera postoji manja kvaliteta.¦Veza nije dovoljna za ovaj kvalitet. U meniju plejera postoji manji kvalitet.¦La conexión no basta para esta calidad. En el menú del reproductor hay una calidad inferior.¦La connexion ne suffit pas pour cette qualité. Le menu du lecteur propose une qualité inférieure.¦La connessione non basta per questa qualità. Nel menu del player c’è una qualità inferiore.¦De verbinding is niet snel genoeg voor deze kwaliteit. In het menu van de speler staat een lagere kwaliteit.¦الاتصال لا يكفي لهذه الجودة. توجد جودة أقل في قائمة المشغل.¦Połączenie nie wystarcza dla tej jakości. W menu odtwarzacza jest niższa jakość.¦网络连接不足以播放此画质。播放器菜单中有更低的画质。¦A ligação não chega para esta qualidade. No menu do reprodutor há uma qualidade inferior.¦החיבור אינו מספיק לאיכות הזו. בתפריט הנגן יש איכות נמוכה יותר.¦З'єднання недостатнє для цієї якості. У меню програвача є нижча якість.
"""
