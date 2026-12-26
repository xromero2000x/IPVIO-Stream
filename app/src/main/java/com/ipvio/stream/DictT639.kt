package com.ipvio.stream

// T-639: message on "Add playlist" while the saved playlists cannot be read.
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT639. Called once at app start (see Lang.kt). */
fun loadT639Texts() {
    I18nCore.load(DictT639)
}

val DictT639 = """
Deine gespeicherten Playlists sind noch da, lassen sich aber gerade nicht lesen.¦Your saved playlists are still there, but cannot be read right now.¦Kayıtlı oynatma listelerin hâlâ duruyor, ancak şu anda okunamıyor.¦Tvoje sačuvane liste su još tu, ali se trenutno ne mogu pročitati.¦Tvoji spremljeni popisi još su tu, ali se trenutačno ne mogu pročitati.¦Tvoje sačuvane liste su još tu, ali trenutno ne mogu da se pročitaju.¦Tus listas guardadas siguen ahí, pero ahora mismo no se pueden leer.¦Vos playlists enregistrées sont toujours là, mais elles sont illisibles pour le moment.¦Le tue playlist salvate ci sono ancora, ma al momento non si possono leggere.¦Je opgeslagen playlists zijn er nog, maar kunnen nu niet worden gelezen.¦قوائم التشغيل المحفوظة ما زالت موجودة، لكن لا يمكن قراءتها الآن.¦Twoje zapisane playlisty nadal istnieją, ale w tej chwili nie można ich odczytać.¦你保存的播放列表仍然存在，但目前无法读取。¦Suas listas salvas ainda estão aí, mas não podem ser lidas no momento.¦הפלייליסטים השמורים עדיין קיימים, אך כרגע אי אפשר לקרוא אותם.¦Твої збережені плейлисти досі на місці, але зараз їх не вдається прочитати.
Warte eine Minute oder starte das Gerät neu, bevor du sie neu hinzufügst.¦Wait a minute or restart the device before you add them again.¦Yeniden eklemeden önce bir dakika bekle veya cihazı yeniden başlat.¦Sačekaj minutu ili ponovo pokreni uređaj prije nego što ih ponovo dodaš.¦Pričekaj minutu ili ponovno pokreni uređaj prije nego što ih ponovno dodaš.¦Sačekaj minut ili ponovo pokreni uređaj pre nego što ih ponovo dodaš.¦Espera un minuto o reinicia el dispositivo antes de volver a añadirlas.¦Attendez une minute ou redémarrez l’appareil avant de les ajouter à nouveau.¦Aspetta un minuto o riavvia il dispositivo prima di aggiungerle di nuovo.¦Wacht een minuut of start het apparaat opnieuw op voordat je ze opnieuw toevoegt.¦انتظر دقيقة أو أعد تشغيل الجهاز قبل إضافتها من جديد.¦Odczekaj minutę lub uruchom urządzenie ponownie, zanim dodasz je jeszcze raz.¦重新添加之前，请等待一分钟或重启设备。¦Espere um minuto ou reinicie o dispositivo antes de adicioná-las novamente.¦המתן דקה או הפעל מחדש את המכשיר לפני שתוסיף אותם שוב.¦Зачекай хвилину або перезапусти пристрій, перш ніж додавати їх знову.
"""
