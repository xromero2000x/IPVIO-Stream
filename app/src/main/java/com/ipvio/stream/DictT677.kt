package com.ipvio.stream

// T-677: the picture keeps standing (PlayerScreen).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the row of DictT677. Called once at app start (see Lang.kt). */
fun loadT677Texts() {
    I18nCore.load(DictT677)
}

internal const val PICTURE_STANDS = "Das Bild bleibt auf diesem Gerät immer wieder stehen. Eine andere Quelle oder ein Neustart des Geräts kann helfen."

val DictT677 = """
Das Bild bleibt auf diesem Gerät immer wieder stehen. Eine andere Quelle oder ein Neustart des Geräts kann helfen.¦The picture keeps freezing on this device. Another source or a restart of the device may help.¦Görüntü bu cihazda sürekli donuyor. Başka bir kaynak veya cihazı yeniden başlatmak yardımcı olabilir.¦Slika se na ovom uređaju stalno zamrzava. Može pomoći drugi izvor ili ponovno pokretanje uređaja.¦Slika se na ovom uređaju stalno zamrzava. Može pomoći drugi izvor ili ponovno pokretanje uređaja.¦Slika se na ovom uređaju stalno zamrzava. Može pomoći drugi izvor ili ponovno pokretanje uređaja.¦La imagen se congela una y otra vez en este dispositivo. Puede ayudar otra fuente o reiniciar el dispositivo.¦L’image se fige sans cesse sur cet appareil. Une autre source ou un redémarrage de l’appareil peut aider.¦L’immagine continua a bloccarsi su questo dispositivo. Può essere utile un’altra sorgente o il riavvio del dispositivo.¦Het beeld blijft op dit apparaat steeds hangen. Een andere bron of het apparaat opnieuw starten kan helpen.¦تتجمد الصورة باستمرار على هذا الجهاز. قد يساعد مصدر آخر أو إعادة تشغيل الجهاز.¦Obraz na tym urządzeniu ciągle się zawiesza. Może pomóc inne źródło lub ponowne uruchomienie urządzenia.¦画面在此设备上反复卡住。更换其他来源或重启设备可能会有帮助。¦A imagem congela repetidamente neste dispositivo. Outra fonte ou reiniciar o dispositivo pode ajudar.¦התמונה קופאת שוב ושוב במכשיר הזה. מקור אחר או הפעלה מחדש של המכשיר עשויים לעזור.¦Зображення на цьому пристрої постійно зависає. Може допомогти інше джерело або перезапуск пристрою.
"""
