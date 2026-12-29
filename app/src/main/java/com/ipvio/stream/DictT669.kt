package com.ipvio.stream

// T-669: a channel that sends nothing. T-668: the provider allows no further connection (PlayerScreen).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT669. Called once at app start (see Lang.kt). */
fun loadT669Texts() {
    I18nCore.load(DictT669)
}

internal const val CHANNEL_SILENT = "Dieser Sender sendet gerade nichts. Manche Sender senden nur während einer Veranstaltung."
internal const val CONNECTION_LIMIT = "Der Anbieter lässt gerade keine weitere Verbindung zu. Die App versucht es gleich noch einmal."

val DictT669 = """
Dieser Sender sendet gerade nichts. Manche Sender senden nur während einer Veranstaltung.¦This channel is not sending anything at the moment. Some channels are only on the air during an event.¦Bu kanal şu anda yayın yapmıyor. Bazı kanallar yalnızca bir etkinlik sırasında yayın yapar.¦Ovaj kanal trenutno ništa ne emituje. Neki kanali emituju samo tokom nekog događaja.¦Ovaj kanal trenutačno ništa ne emitira. Neki kanali emitiraju samo tijekom nekog događaja.¦Ovaj kanal trenutno ništa ne emituje. Neki kanali emituju samo tokom nekog događaja.¦Este canal no emite nada en este momento. Algunos canales solo emiten durante un evento.¦Cette chaîne ne diffuse rien en ce moment. Certaines chaînes ne diffusent que pendant un événement.¦Questo canale al momento non trasmette nulla. Alcuni canali trasmettono solo durante un evento.¦Deze zender zendt op dit moment niets uit. Sommige zenders zenden alleen uit tijdens een evenement.¦هذه القناة لا تبث شيئًا حاليًا. بعض القنوات تبث فقط أثناء حدث معين.¦Ten kanał obecnie nic nie nadaje. Niektóre kanały nadają tylko podczas wydarzenia.¦该频道目前没有播出内容。有些频道只在活动期间播出。¦Este canal não está transmitindo nada no momento. Alguns canais só transmitem durante um evento.¦הערוץ הזה לא משדר כלום כרגע. חלק מהערוצים משדרים רק בזמן אירוע.¦Цей канал зараз нічого не транслює. Деякі канали працюють лише під час події.
Der Anbieter lässt gerade keine weitere Verbindung zu. Die App versucht es gleich noch einmal.¦The provider allows no further connection at the moment. The app tries again shortly.¦Sağlayıcı şu anda başka bir bağlantıya izin vermiyor. Uygulama birazdan yeniden deneyecek.¦Provajder trenutno ne dozvoljava dodatnu vezu. Aplikacija će uskoro pokušati ponovo.¦Pružatelj trenutačno ne dopušta dodatnu vezu. Aplikacija će uskoro pokušati ponovno.¦Provajder trenutno ne dozvoljava dodatnu vezu. Aplikacija će uskoro pokušati ponovo.¦El proveedor no permite otra conexión en este momento. La aplicación lo intentará de nuevo en breve.¦Le fournisseur n’autorise pas d’autre connexion pour le moment. L’application réessaie dans un instant.¦Il fornitore al momento non consente un’altra connessione. L’app riproverà tra poco.¦De aanbieder staat op dit moment geen extra verbinding toe. De app probeert het zo opnieuw.¦لا يسمح المزود باتصال آخر حاليًا. سيعيد التطبيق المحاولة بعد قليل.¦Dostawca nie zezwala teraz na kolejne połączenie. Aplikacja za chwilę spróbuje ponownie.¦提供商目前不允许更多连接。应用稍后会重试。¦O provedor não permite outra conexão no momento. O aplicativo tentará novamente em breve.¦הספק לא מאפשר כרגע חיבור נוסף. האפליקציה תנסה שוב בעוד רגע.¦Провайдер зараз не дозволяє ще одне з’єднання. Застосунок невдовзі спробує знову.
"""
