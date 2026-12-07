package com.example.data.catalog

import com.example.data.model.CatalogMedia
import com.example.data.model.MangaChapter
import com.example.data.model.MangaPage
import com.example.data.model.MediaEpisode
import com.example.data.model.MediaSection
import com.example.data.model.SubscriptionPlan
import com.example.data.model.UpcomingRelease

object CuratedCatalog {

    private const val STREAM_BIG_BUCK = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
    private const val STREAM_ELEPHANTS = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"
    private const val STREAM_SINTEL = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
    private const val STREAM_TEARS = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4"
    private const val STREAM_BLAZES = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
    private const val STREAM_ESCAPES = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4"
    private const val STREAM_FUN = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4"
    private const val STREAM_JOY = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoy.mp4"
    private const val STREAM_MELTDOWNS = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerMeltdowns.mp4"
    private const val STREAM_SUBARU = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/SubaruOutbackOnStreetAndDirt.mp4"
    private const val STREAM_BULLRUN = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/WeAreGoingOnBullrun.mp4"

    private const val IMG_SINTEL = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/Sintel.jpg"
    private const val IMG_TEARS = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/TearsOfSteel.jpg"
    private const val IMG_BIG_BUCK = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg"
    private const val IMG_ELEPHANTS = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ElephantsDream.jpg"
    private const val IMG_BLAZES = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerBlazes.jpg"
    private const val IMG_ESCAPES = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerEscapes.jpg"
    private const val IMG_FUN = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerFun.jpg"
    private const val IMG_JOY = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerJoy.jpg"
    private const val IMG_MELTDOWNS = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerMeltdowns.jpg"
    private const val IMG_SUBARU = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/SubaruOutbackOnStreetAndDirt.jpg"
    private const val IMG_BULLRUN = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/WeAreGoingOnBullrun.jpg"

    val sampleStreams: List<Pair<String, String>> = listOf(
        "Sintel (Action / Fantaisie HD)" to STREAM_SINTEL,
        "Tears of Steel (Sci-Fi HD)" to STREAM_TEARS,
        "For Bigger Blazes (Action Rapide)" to STREAM_BLAZES,
        "For Bigger Escapes (Aventure Rapide)" to STREAM_ESCAPES,
        "Big Buck Bunny (Animation HD)" to STREAM_BIG_BUCK,
        "Elephants Dream (Surréaliste)" to STREAM_ELEPHANTS
    )

    val samplePosters: List<Pair<String, String>> = listOf(
        "Action / Dragon" to IMG_SINTEL,
        "Sci-Fi / Cyber" to IMG_TEARS,
        "Animation" to IMG_BIG_BUCK,
        "Surréaliste" to IMG_ELEPHANTS,
        "Suspense / Feu" to IMG_BLAZES,
        "Aventure" to IMG_ESCAPES,
        "Comédie" to IMG_FUN,
        "Horreur / Minuit" to IMG_MELTDOWNS
    )

    val allGenres: List<String> = listOf(
        "Drame", "Action", "Comédie", "Horreur", "Science-Fiction",
        "Thriller", "Documentaire", "Shonen", "Seinen", "Fantaisie", "Isekai", "Policier"
    )

    val upcomingReleases: List<UpcomingRelease> = listOf(
        UpcomingRelease(
            id = "up_etalon_fer",
            title = "L'Étalon de Fer",
            synopsis = "Un ancien champion cycliste de Bobo-Dioulasso prépare le plus grand tour d'Afrique de l'Ouest contre vents et machinations.",
            section = MediaSection.FILMS,
            category = "Drame",
            releaseDateLabel = "dans 3 jours",
            studioName = "Ciné Faso Studios",
            posterUrl = IMG_BULLRUN,
            trailerUrl = STREAM_BLAZES,
            requiredPlan = SubscriptionPlan.FREE
        ),
        UpcomingRelease(
            id = "up_eclipse_ouaga",
            title = "Éclipse sur Koulouba",
            synopsis = "Série d'espionnage haletante : quand les archives secrètes du ministère disparaissent pendant une panne générale.",
            section = MediaSection.SERIES,
            category = "Thriller",
            releaseDateLabel = "le 14 Décembre",
            studioName = "Sya Pictures",
            posterUrl = IMG_BLAZES,
            trailerUrl = STREAM_ESCAPES,
            requiredPlan = SubscriptionPlan.ESSENTIAL
        ),
        UpcomingRelease(
            id = "up_ronin_sahel",
            title = "Kaze : Le Ronin du Sahel",
            synopsis = "Nouvel animé & manga explosif mêlant arts martiaux anciens et pouvoirs solaires au sommet des falaises de Sindou.",
            section = MediaSection.MANGA,
            category = "Shonen",
            releaseDateLabel = "le 20 Décembre",
            studioName = "Sahel Animé",
            posterUrl = IMG_SINTEL,
            trailerUrl = STREAM_SINTEL,
            requiredPlan = SubscriptionPlan.FREE
        ),
        UpcomingRelease(
            id = "up_minuit_gare",
            title = "Dernier Train de Minuit",
            synopsis = "Un huis clos d'horreur surnaturelle à bord du train reliant Ouagadougou à Abidjan par nuit de tempête.",
            section = MediaSection.FILMS,
            category = "Horreur",
            releaseDateLabel = "le 28 Décembre",
            studioName = "Studio Minuit",
            posterUrl = IMG_MELTDOWNS,
            trailerUrl = STREAM_MELTDOWNS,
            requiredPlan = SubscriptionPlan.VIP
        )
    )

    val items: List<CatalogMedia> = listOf(
        // === FILMS ===
        CatalogMedia(
            id = "film_les_larmes_acier",
            creatorId = "studio_ouaga_official",
            creatorName = "Ciné Faso Studios",
            title = "Les Larmes d'Acier",
            synopsis = "Dans un futur néo-industriel, une équipe de chercheurs et d'anciens combattants tente de désamorcer une rébellion cybernétique au cœur de la citadelle.",
            section = MediaSection.FILMS.name,
            category = "Science-Fiction",
            genres = listOf("Science-Fiction", "Action", "Drame"),
            releaseYear = 2026,
            durationMinutes = 12,
            maturityRating = "+12",
            posterUrl = IMG_TEARS,
            backdropUrl = IMG_TEARS,
            videoUrl = STREAM_TEARS,
            trailerUrl = STREAM_BLAZES,
            requiredPlan = SubscriptionPlan.FREE.name,
            rating = 9.2,
            viewsCount = 18420,
            downloadsCount = 4120,
            featured = true,
            bundledOnly = true
        ),
        CatalogMedia(
            id = "film_sintel_dragon",
            creatorId = "studio_burkina_anim",
            creatorName = "Sahel Cinéma",
            title = "Sintel : La Quête du Dragon",
            synopsis = "Une jeune guerrière parcourt des contrées enneigées et hostiles à la recherche de son compagnon ailé disparu, affrontant gardiens anciens et illusions.",
            section = MediaSection.FILMS.name,
            category = "Action",
            genres = listOf("Action", "Fantaisie", "Drame"),
            releaseYear = 2025,
            durationMinutes = 15,
            maturityRating = "+12",
            posterUrl = IMG_SINTEL,
            backdropUrl = IMG_SINTEL,
            videoUrl = STREAM_SINTEL,
            trailerUrl = STREAM_ESCAPES,
            requiredPlan = SubscriptionPlan.FREE.name,
            rating = 9.4,
            viewsCount = 24100,
            downloadsCount = 6310,
            featured = true,
            bundledOnly = true
        ),
        CatalogMedia(
            id = "film_nuit_bobo",
            creatorId = "studio_ouaga_official",
            creatorName = "Ciné Faso Studios",
            title = "Nuit Blanche à Ouaga",
            synopsis = "Une comédie électrique où trois amis musiciens doivent retrouver leur guitare fétiche avant le concert d'ouverture du festival panafricain.",
            section = MediaSection.FILMS.name,
            category = "Comédie",
            genres = listOf("Comédie", "Aventure"),
            releaseYear = 2026,
            durationMinutes = 98,
            maturityRating = "TP",
            posterUrl = IMG_FUN,
            backdropUrl = IMG_FUN,
            videoUrl = STREAM_FUN,
            trailerUrl = STREAM_JOY,
            requiredPlan = SubscriptionPlan.FREE.name,
            rating = 8.6,
            viewsCount = 14900,
            downloadsCount = 2900,
            featured = false,
            bundledOnly = true
        ),
        CatalogMedia(
            id = "film_ombres_sombre",
            creatorId = "studio_koudougou",
            creatorName = "Studio Minuit",
            title = "Les Ombres du Tambour",
            synopsis = "Lorsque le vieux cinéma abandonné du quartier rouvre mystérieusement ses portes à minuit, chaque projection réveille un secret enfoui depuis trente ans.",
            section = MediaSection.FILMS.name,
            category = "Horreur",
            genres = listOf("Horreur", "Thriller"),
            releaseYear = 2026,
            durationMinutes = 104,
            maturityRating = "+16",
            posterUrl = IMG_MELTDOWNS,
            backdropUrl = IMG_MELTDOWNS,
            videoUrl = STREAM_MELTDOWNS,
            trailerUrl = STREAM_MELTDOWNS,
            requiredPlan = SubscriptionPlan.ESSENTIAL.name,
            rating = 8.8,
            viewsCount = 11300,
            downloadsCount = 3450,
            featured = false,
            bundledOnly = true
        ),
        CatalogMedia(
            id = "film_horizon_sahel",
            creatorId = "studio_ouaga_official",
            creatorName = "Ciné Faso Studios",
            title = "Horizon du Sahel",
            synopsis = "Le parcours poignant d'une jeune réalisatrice burkinabè déterminée à restaurer les pellicules oubliées de son grand-père.",
            section = MediaSection.FILMS.name,
            category = "Drame",
            genres = listOf("Drame", "Documentaire"),
            releaseYear = 2025,
            durationMinutes = 116,
            maturityRating = "TP",
            posterUrl = IMG_JOY,
            backdropUrl = IMG_JOY,
            videoUrl = STREAM_JOY,
            trailerUrl = STREAM_FUN,
            requiredPlan = SubscriptionPlan.FREE.name,
            rating = 9.0,
            viewsCount = 9840,
            downloadsCount = 2110,
            featured = false,
            bundledOnly = true
        ),
        CatalogMedia(
            id = "film_route_poussiere",
            creatorId = "studio_bobodioulasso",
            creatorName = "Sya Pictures",
            title = "La Route de Latérite",
            synopsis = "Course contre la montre à travers la savane et les pistes rouges pour livrer un convoi médical vital avant la saison des pluies.",
            section = MediaSection.FILMS.name,
            category = "Thriller",
            genres = listOf("Thriller", "Action"),
            releaseYear = 2026,
            durationMinutes = 95,
            maturityRating = "+12",
            posterUrl = IMG_SUBARU,
            backdropUrl = IMG_SUBARU,
            videoUrl = STREAM_SUBARU,
            trailerUrl = STREAM_ESCAPES,
            requiredPlan = SubscriptionPlan.ESSENTIAL.name,
            rating = 8.4,
            viewsCount = 7420,
            downloadsCount = 1850,
            featured = false,
            bundledOnly = true
        ),
        CatalogMedia(
            id = "film_memoires_fespaco",
            creatorId = "studio_ouaga_official",
            creatorName = "Ciné Faso Studios",
            title = "Mémoires d'Écran d'Or",
            synopsis = "Documentaire immersif dans les coulisses des grands plateaux africains, des artisans de la lumière aux nouveaux cinéastes indépendants.",
            section = MediaSection.FILMS.name,
            category = "Documentaire",
            genres = listOf("Documentaire", "Drame"),
            releaseYear = 2026,
            durationMinutes = 78,
            maturityRating = "TP",
            posterUrl = IMG_BULLRUN,
            backdropUrl = IMG_BULLRUN,
            videoUrl = STREAM_BULLRUN,
            trailerUrl = STREAM_JOY,
            requiredPlan = SubscriptionPlan.FREE.name,
            rating = 8.9,
            viewsCount = 6120,
            downloadsCount = 1230,
            featured = false,
            bundledOnly = true
        ),

        // === SERIES ===
        CatalogMedia(
            id = "serie_brigade_ouaga",
            creatorId = "studio_ouaga_official",
            creatorName = "Ciné Faso Studios",
            title = "Brigade Kadiogo",
            synopsis = "Une unité d'élite enquête sur un réseau de cyber-braquages financiers entre Ouagadougou, Abidjan et Dakar.",
            section = MediaSection.SERIES.name,
            category = "Policier",
            genres = listOf("Policier", "Thriller", "Action"),
            releaseYear = 2026,
            durationMinutes = 48,
            maturityRating = "+16",
            posterUrl = IMG_BLAZES,
            backdropUrl = IMG_BLAZES,
            videoUrl = STREAM_BLAZES,
            trailerUrl = STREAM_BLAZES,
            requiredPlan = SubscriptionPlan.FREE.name,
            rating = 9.1,
            viewsCount = 31200,
            downloadsCount = 8750,
            featured = true,
            episodes = listOf(
                MediaEpisode(1, "Épisode 1 : Signal Crypté", 46, STREAM_BLAZES).toMap(),
                MediaEpisode(2, "Épisode 2 : L'Ombre du Marché", 48, STREAM_ESCAPES).toMap(),
                MediaEpisode(3, "Épisode 3 : Point de Rupture", 51, STREAM_TEARS).toMap()
            ),
            bundledOnly = true
        ),
        CatalogMedia(
            id = "serie_royaume_savane",
            creatorId = "studio_bobodioulasso",
            creatorName = "Sya Pictures",
            title = "Les Héritiers du Royaume",
            synopsis = "Fresque historique et dramatique autour d'une dynastie légendaire confrontée aux alliances secrètes et aux ambitions de pouvoir.",
            section = MediaSection.SERIES.name,
            category = "Historique",
            genres = listOf("Historique", "Drame"),
            releaseYear = 2025,
            durationMinutes = 52,
            maturityRating = "+12",
            posterUrl = IMG_ESCAPES,
            backdropUrl = IMG_ESCAPES,
            videoUrl = STREAM_ESCAPES,
            trailerUrl = STREAM_ESCAPES,
            requiredPlan = SubscriptionPlan.ESSENTIAL.name,
            rating = 9.3,
            viewsCount = 19400,
            downloadsCount = 5210,
            featured = false,
            episodes = listOf(
                MediaEpisode(1, "Épisode 1 : Le Serment d'Or", 52, STREAM_ESCAPES).toMap(),
                MediaEpisode(2, "Épisode 2 : La Cour des Anciens", 49, STREAM_SINTEL).toMap(),
                MediaEpisode(3, "Épisode 3 : L'Éclipse", 55, STREAM_BLAZES).toMap()
            ),
            bundledOnly = true
        ),
        CatalogMedia(
            id = "serie_maquis_folie",
            creatorId = "studio_ouaga_official",
            creatorName = "Ciné Faso Studios",
            title = "Le Grand Maquis",
            synopsis = "Série comique quotidienne : dans le maquis le plus populaire de la ville, clients extravagants et gérante intrépide enchaînent les quiproquos.",
            section = MediaSection.SERIES.name,
            category = "Comédie",
            genres = listOf("Comédie", "Drame"),
            releaseYear = 2026,
            durationMinutes = 28,
            maturityRating = "TP",
            posterUrl = IMG_BIG_BUCK,
            backdropUrl = IMG_BIG_BUCK,
            videoUrl = STREAM_BIG_BUCK,
            trailerUrl = STREAM_FUN,
            requiredPlan = SubscriptionPlan.FREE.name,
            rating = 8.7,
            viewsCount = 27800,
            downloadsCount = 7400,
            featured = false,
            episodes = listOf(
                MediaEpisode(1, "Épisode 1 : Brochettes VIP", 26, STREAM_BIG_BUCK).toMap(),
                MediaEpisode(2, "Épisode 2 : Le Mariage Surprise", 28, STREAM_FUN).toMap(),
                MediaEpisode(3, "Épisode 3 : Panne de Son", 27, STREAM_JOY).toMap()
            ),
            bundledOnly = true
        ),
        CatalogMedia(
            id = "serie_machine_reves",
            creatorId = "studio_koudougou",
            creatorName = "Studio Minuit",
            title = "La Machine des Songes",
            synopsis = "Deux ingénieurs découvrent une tour mécanique abandonnée capable d'enregistrer les cauchemars collectifs d'une métropole.",
            section = MediaSection.SERIES.name,
            category = "Fantastique",
            genres = listOf("Fantastique", "Science-Fiction", "Thriller"),
            releaseYear = 2026,
            durationMinutes = 42,
            maturityRating = "+16",
            posterUrl = IMG_ELEPHANTS,
            backdropUrl = IMG_ELEPHANTS,
            videoUrl = STREAM_ELEPHANTS,
            trailerUrl = STREAM_MELTDOWNS,
            requiredPlan = SubscriptionPlan.VIP.name,
            rating = 9.0,
            viewsCount = 12300,
            downloadsCount = 3980,
            featured = false,
            episodes = listOf(
                MediaEpisode(1, "Épisode 1 : Rouages", 42, STREAM_ELEPHANTS).toMap(),
                MediaEpisode(2, "Épisode 2 : Fréquence Zéro", 44, STREAM_MELTDOWNS).toMap()
            ),
            bundledOnly = true
        ),

        // === MANGA & ANIME (avec Épisodes Animé + Chapitres Scans Manga) ===
        CatalogMedia(
            id = "manga_lame_soleil",
            creatorId = "studio_burkina_anim",
            creatorName = "Sahel Animé",
            title = "Kiba : La Lame du Soleil",
            synopsis = "Un jeune forgeron doté d'une énergie ancestrale intègre l'académie des Chasseurs d'Éclipse pour protéger les cités flottantes.",
            section = MediaSection.MANGA.name,
            category = "Shonen",
            genres = listOf("Shonen", "Action", "Fantaisie"),
            releaseYear = 2026,
            durationMinutes = 24,
            maturityRating = "+12",
            posterUrl = IMG_SINTEL,
            backdropUrl = IMG_SINTEL,
            videoUrl = STREAM_SINTEL,
            trailerUrl = STREAM_BLAZES,
            requiredPlan = SubscriptionPlan.FREE.name,
            rating = 9.5,
            viewsCount = 42500,
            downloadsCount = 11900,
            featured = true,
            episodes = listOf(
                MediaEpisode(1, "Épisode 1 : L'Éveil de la Braise", 24, STREAM_SINTEL).toMap(),
                MediaEpisode(2, "Épisode 2 : Le Tournoi d'Obsidienne", 24, STREAM_BLAZES).toMap(),
                MediaEpisode(3, "Épisode 3 : Serment de Fer", 25, STREAM_TEARS).toMap()
            ),
            mangaChapters = listOf(
                MangaChapter(
                    number = 1,
                    title = "Chapitre 1 : La Forge Éternelle",
                    pages = listOf(
                        MangaPage(1, IMG_SINTEL, "« Ce métal ne pliera jamais devant l'ombre ! »", "Planche 1 • L'atelier des cimes"),
                        MangaPage(2, IMG_BLAZES, "Une étincelle dorée déchire la nuit au-dessus de la citadelle.", "Planche 2 • L'éveil du sceau"),
                        MangaPage(3, IMG_ESCAPES, "Les gardiens d'Éclipse descendent des nuages en formation de combat.", "Planche 3 • L'assaut"),
                        MangaPage(4, IMG_TEARS, "Kiba saisit la Lame du Soleil pour la première fois.", "Planche 4 • Le serment")
                    )
                ),
                MangaChapter(
                    number = 2,
                    title = "Chapitre 2 : L'Épreuve d'Obsidienne",
                    pages = listOf(
                        MangaPage(1, IMG_TEARS, "Dans l'arène suspendue, chaque pas fait vibrer le cristal.", "Planche 1 • Face à face"),
                        MangaPage(2, IMG_MELTDOWNS, "« Montre-moi la vraie flamme de ton clan, jeune forgeron ! »", "Planche 2 • Choc des lames"),
                        MangaPage(3, IMG_SINTEL, "Une technique secrète surgit dans un tourbillon de braises.", "Planche 3 • Technique ultime")
                    )
                )
            ),
            bundledOnly = true
        ),
        CatalogMedia(
            id = "manga_protocole_neon",
            creatorId = "studio_burkina_anim",
            creatorName = "Sahel Animé",
            title = "Protocole Néon 2099",
            synopsis = "Dans une mégapole cybernétique pluvieuse, un détective androïde enquête sur des mémoires piratées à haute tension.",
            section = MediaSection.MANGA.name,
            category = "Seinen",
            genres = listOf("Seinen", "Sci-Fi", "Thriller"),
            releaseYear = 2026,
            durationMinutes = 26,
            maturityRating = "+16",
            posterUrl = IMG_TEARS,
            backdropUrl = IMG_TEARS,
            videoUrl = STREAM_TEARS,
            trailerUrl = STREAM_TEARS,
            requiredPlan = SubscriptionPlan.ESSENTIAL.name,
            rating = 9.2,
            viewsCount = 29400,
            downloadsCount = 8200,
            featured = false,
            episodes = listOf(
                MediaEpisode(1, "Épisode 1 : Cortex Brisé", 26, STREAM_TEARS).toMap(),
                MediaEpisode(2, "Épisode 2 : Fantôme sur le Réseau", 25, STREAM_ELEPHANTS).toMap()
            ),
            mangaChapters = listOf(
                MangaChapter(
                    number = 1,
                    title = "Chapitre 1 : Pluie de Données",
                    pages = listOf(
                        MangaPage(1, IMG_TEARS, "Secteur 9 — 02h41. Les néons reflètent les souvenirs effacés.", "Planche 1 • District Cyber"),
                        MangaPage(2, IMG_ELEPHANTS, "« Quelqu'un a réécrit la mémoire du gouverneur. »", "Planche 2 • Intrusion"),
                        MangaPage(3, IMG_BLAZES, "Course-poursuite sur les passerelles magnétiques.", "Planche 3 • Traque nocturne")
                    )
                )
            ),
            bundledOnly = true
        ),
        CatalogMedia(
            id = "manga_monde_autre",
            creatorId = "studio_koudougou",
            creatorName = "Studio Minuit",
            title = "Chroniques d'Aethelgard",
            synopsis = "Téléporté dans un monde de grimoires et de dragons mécaniques, un étudiant en cinéma utilise ses connaissances pour bâtir une guilde imbattable.",
            section = MediaSection.MANGA.name,
            category = "Isekai",
            genres = listOf("Isekai", "Fantaisie", "Aventure"),
            releaseYear = 2025,
            durationMinutes = 24,
            maturityRating = "+12",
            posterUrl = IMG_BIG_BUCK,
            backdropUrl = IMG_BIG_BUCK,
            videoUrl = STREAM_BIG_BUCK,
            trailerUrl = STREAM_ESCAPES,
            requiredPlan = SubscriptionPlan.FREE.name,
            rating = 8.9,
            viewsCount = 21700,
            downloadsCount = 6100,
            featured = false,
            episodes = listOf(
                MediaEpisode(1, "Épisode 1 : Nouveau Chapitre", 24, STREAM_BIG_BUCK).toMap(),
                MediaEpisode(2, "Épisode 2 : La Guilde Écarlate", 24, STREAM_ESCAPES).toMap()
            ),
            mangaChapters = listOf(
                MangaChapter(
                    number = 1,
                    title = "Chapitre 1 : Portail d'Or",
                    pages = listOf(
                        MangaPage(1, IMG_BIG_BUCK, "Un projecteur ancien s'illumine et ouvre une faille dimensionnelle.", "Planche 1 • Le passage"),
                        MangaPage(2, IMG_ESCAPES, "La cité d'Aethelgard se dévoile sous deux soleils.", "Planche 2 • Nouveau monde"),
                        MangaPage(3, IMG_FUN, "Première quête acceptée à la taverne des aventuriers !", "Planche 3 • La Guilde")
                    )
                )
            ),
            bundledOnly = true
        ),
        CatalogMedia(
            id = "manga_gardien_ombres",
            creatorId = "studio_burkina_anim",
            creatorName = "Sahel Animé",
            title = "Shinobi du Crépuscule",
            synopsis = "Dernier héritier d'un clan oublié, Kenji doit maîtriser les cinq sceaux élémentaires avant la lune rouge.",
            section = MediaSection.MANGA.name,
            category = "Action",
            genres = listOf("Action", "Shonen", "Fantaisie"),
            releaseYear = 2026,
            durationMinutes = 24,
            maturityRating = "+12",
            posterUrl = IMG_MELTDOWNS,
            backdropUrl = IMG_MELTDOWNS,
            videoUrl = STREAM_MELTDOWNS,
            trailerUrl = STREAM_SINTEL,
            requiredPlan = SubscriptionPlan.VIP.name,
            rating = 9.1,
            viewsCount = 18600,
            downloadsCount = 5400,
            featured = false,
            episodes = listOf(
                MediaEpisode(1, "Épisode 1 : Le Premier Sceau", 24, STREAM_MELTDOWNS).toMap(),
                MediaEpisode(2, "Épisode 2 : Duel sous la Pluie", 24, STREAM_SINTEL).toMap()
            ),
            mangaChapters = listOf(
                MangaChapter(
                    number = 1,
                    title = "Chapitre 1 : Lune Pourpre",
                    pages = listOf(
                        MangaPage(1, IMG_MELTDOWNS, "Sous la lune rouge, les anciens parchemins s'enflamment.", "Planche 1 • L'héritage"),
                        MangaPage(2, IMG_SINTEL, "Kenji invoque le premier sceau élémentaire.", "Planche 2 • Maîtrise")
                    )
                )
            ),
            bundledOnly = true
        )
    )
}
