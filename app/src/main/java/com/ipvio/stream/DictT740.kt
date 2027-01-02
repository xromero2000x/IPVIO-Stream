package com.ipvio.stream

// T-740: names of the black and red colours.
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers. The German text is the translation key (CLAUDE.md section 5).

/** Registers the rows of DictT740. Called once at app start (see Lang.kt). */
fun loadT740Texts() {
    I18nCore.load(DictT740)
}

val DictT740 = """
Kinorot¦Cinema red¦Sinema kırmızısı¦Kino crvena¦Kino crvena¦Bioskopska crvena¦Rojo cine¦Rouge cinéma¦Rosso cinema¦Bioscooprood¦أحمر سينمائي¦Kinowa czerwień¦影院红¦Vermelho cinema¦אדום קולנוע¦Кіночервоний
Kinoschwarz¦Cinema black¦Sinema siyahı¦Kino crna¦Kino crna¦Bioskopska crna¦Negro cine¦Noir cinéma¦Nero cinema¦Bioscoopzwart¦أسود سينمائي¦Kinowa czerń¦影院黑¦Preto cinema¦שחור קולנוע¦Кіночорний
Kinoabend¦Cinema evening¦Sinema akşamı¦Kino večer¦Kino večer¦Bioskopsko veče¦Noche de cine¦Soirée cinéma¦Serata cinema¦Bioscoopavond¦أمسية سينمائية¦Wieczór kinowy¦影院之夜¦Noite de cinema¦ערב קולנוע¦Кіновечір
IPVIO klassisch¦IPVIO classic¦Klasik IPVIO¦IPVIO klasik¦IPVIO klasik¦IPVIO klasik¦IPVIO clásico¦IPVIO classique¦IPVIO classico¦IPVIO klassiek¦IPVIO الكلاسيكي¦IPVIO klasyczny¦IPVIO 经典¦IPVIO clássico¦IPVIO קלאסי¦IPVIO класичний
"""
