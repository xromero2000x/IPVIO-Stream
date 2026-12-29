package com.ipvio.stream

// T-663: a picture with 10 bit that the decoder of the device does not name (PlayerScreen).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT663. Called once at app start (see Lang.kt). */
fun loadT663Texts() {
    I18nCore.load(DictT663)
}

internal const val PICTURE_10_BIT = "Dieses Bild hat 10 Bit; dieses Gerät unterstützt das laut eigenen Angaben nicht. Es kann schwarz bleiben oder falsche Farben haben."

val DictT663 = """
Dieses Bild hat 10 Bit; dieses Gerät unterstützt das laut eigenen Angaben nicht. Es kann schwarz bleiben oder falsche Farben haben.¦This picture has 10 bit, which this device says it does not support. It may stay black or show wrong colours.¦Bu görüntü 10 bit; cihaz bunu desteklemediğini bildiriyor. Ekran siyah kalabilir veya renkler yanlış olabilir.¦Ova slika ima 10 bita, a uređaj navodi da to ne podržava. Može ostati crna ili imati pogrešne boje.¦Ova slika ima 10 bita, a uređaj navodi da to ne podržava. Može ostati crna ili imati pogrešne boje.¦Ova slika ima 10 bita, a uređaj navodi da to ne podržava. Može ostati crna ili imati pogrešne boje.¦Esta imagen es de 10 bits y el dispositivo indica que no los admite. Puede quedarse en negro o mostrar colores incorrectos.¦Cette image est en 10 bits, que cet appareil indique ne pas prendre en charge. Elle peut rester noire ou avoir de mauvaises couleurs.¦Questa immagine è a 10 bit e il dispositivo indica di non supportarli. Può restare nera o mostrare colori sbagliati.¦Dit beeld heeft 10 bit en dit apparaat geeft aan dat niet te ondersteunen. Het kan zwart blijven of verkeerde kleuren tonen.¦هذه الصورة بعمق 10 بت، والجهاز يذكر أنه لا يدعم ذلك. قد تبقى سوداء أو تظهر بألوان خاطئة.¦Ten obraz ma 10 bitów, a urządzenie podaje, że ich nie obsługuje. Może pozostać czarny lub mieć błędne kolory.¦此画面为 10 位色深，本设备标明不支持。画面可能保持黑屏或颜色错误。¦Esta imagem tem 10 bits e o dispositivo indica que não os suporta. Pode ficar preta ou mostrar cores erradas.¦לתמונה זו 10 סיביות, והמכשיר מציין שאינו תומך בכך. היא עלולה להישאר שחורה או להציג צבעים שגויים.¦Це зображення має 10 біт, а пристрій вказує, що не підтримує їх. Воно може залишитися чорним або мати неправильні кольори.
"""
