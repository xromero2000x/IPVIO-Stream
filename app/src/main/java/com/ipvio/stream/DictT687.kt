package com.ipvio.stream

// T-687: titles in the search of Movies and Series > Categories.
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT687. Called once at app start (see Lang.kt). */
fun loadT687Texts() {
    I18nCore.load(DictT687)
}

val DictT687 = """
Filme gefunden¦Movies found¦Bulunan filmler¦Pronađeni filmovi¦Pronađeni filmovi¦Pronađeni filmovi¦Películas encontradas¦Films trouvés¦Film trovati¦Films gevonden¦الأفلام الموجودة¦Znalezione filmy¦找到的电影¦Filmes encontrados¦סרטים שנמצאו¦Знайдені фільми
Serien gefunden¦Series found¦Bulunan diziler¦Pronađene serije¦Pronađene serije¦Pronađene serije¦Series encontradas¦Séries trouvées¦Serie trovate¦Series gevonden¦المسلسلات الموجودة¦Znalezione seriale¦找到的剧集¦Séries encontradas¦סדרות שנמצאו¦Знайдені серіали
Titel oder Kategorie¦Title or category¦Başlık veya kategori¦Naslov ili kategorija¦Naslov ili kategorija¦Naslov ili kategorija¦Título o categoría¦Titre ou catégorie¦Titolo o categoria¦Titel of categorie¦عنوان أو فئة¦Tytuł lub kategoria¦标题或分类¦Título ou categoria¦כותר או קטגוריה¦Назва або категорія
"""
