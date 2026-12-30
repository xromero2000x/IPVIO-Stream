package com.ipvio.stream

// T-716: the rows "New releases" on Home.
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT716. Called once at app start (see Lang.kt). */
fun loadT716Texts() {
    I18nCore.load(DictT716)
}

val DictT716 = """
Neuheiten · Filme¦New releases · Movies¦Yeni çıkanlar · Filmler¦Novosti · Filmovi¦Novosti · Filmovi¦Novosti · Filmovi¦Novedades · Películas¦Nouveautés · Films¦Novità · Film¦Nieuwe releases · Films¦إصدارات جديدة · أفلام¦Nowości · Filmy¦新片上线 · 电影¦Novidades · Filmes¦חדשים · סרטים¦Новинки · Фільми
Neuheiten · Serien¦New releases · Series¦Yeni çıkanlar · Diziler¦Novosti · Serije¦Novosti · Serije¦Novosti · Serije¦Novedades · Series¦Nouveautés · Séries¦Novità · Serie¦Nieuwe releases · Series¦إصدارات جديدة · مسلسلات¦Nowości · Seriale¦新片上线 · 剧集¦Novidades · Séries¦חדשים · סדרות¦Новинки · Серіали
Aus der Kategorie für Neuheiten deiner Playlist¦From your playlist’s category for new releases¦Listenizdeki yeni çıkanlar kategorisinden¦Iz kategorije novosti tvoje playliste¦Iz kategorije novosti tvoje playliste¦Iz kategorije novosti tvoje playliste¦De la categoría de novedades de tu lista¦De la catégorie « nouveautés » de votre playlist¦Dalla categoria delle novità della tua playlist¦Uit de categorie met nieuwe releases van je playlist¦من فئة الإصدارات الجديدة في قائمتك¦Z kategorii nowości twojej playlisty¦来自播放列表中的新片分类¦Da categoria de novidades da sua playlist¦מהקטגוריה של התכנים החדשים בפלייליסט שלך¦З категорії новинок вашого плейлиста
"""
