package de.pianoflow.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import de.pianoflow.ui.practice.*
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import de.pianoflow.data.*
import de.pianoflow.ui.home.*
import de.pianoflow.ui.library.LibraryScreen
import de.pianoflow.ui.library.GenresScreen
import de.pianoflow.ui.recordings.RecordingsScreen
import de.pianoflow.ui.recordings.CompareScreen
import de.pianoflow.ui.recordings.TranscribeScreen
import de.pianoflow.ui.files.FilesScreen
import de.pianoflow.ui.scales.ScalesScreen
import de.pianoflow.domain.ScaleSong
import de.pianoflow.ui.online.OnlineScreen
import de.pianoflow.ui.web.WebSearchScreen
import de.pianoflow.ui.settings.SettingsScreen
import de.pianoflow.ui.song.SongScreen
import de.pianoflow.ui.editor.EditorScreen
import de.pianoflow.ui.importer.ImportScreen
import de.pianoflow.ui.mic.MicTestScreen
import de.pianoflow.ui.learn.LearnScreen
import de.pianoflow.ui.stats.StatsScreen

private val libraryTiles = mapOf(
    "Alle Lieder" to "ALL", "Leichte Lieder" to "EASY", "Mittlere Lieder" to "MEDIUM",
    "Weitermachen" to "RECENT", "Schwere Lieder" to "HARD", "Neue Lieder" to "NEW", "Meine Favoriten" to "FAV",
)

@Composable
fun AppNav(repo: SettingsRepository, settings: AppSettings) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val tabs = listOf(Triple("home", "🏠", "Start"), Triple("practice", "🎯", "Üben"), Triple("stats", "📈", "Statistik"), Triple("profile", "👤", "Profil"))
    fun goTab(route: String) = nav.navigate(route) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (current in tabs.map { it.first }) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                tabs.forEach { (route, emoji, label) ->
                    NavigationBarItem(selected = current == route, onClick = { if (current != route) goTab(route) },
                        icon = { Text(emoji, fontSize = if (current == route) 26.sp else 21.sp) }, label = { Text(label) })
                }
            }
        },
    ) { inner ->
    NavHost(nav, startDestination = "home", modifier = Modifier.padding(inner)) {
        composable("home") {
            HomeScreen(
                name = settings.profileName,
                palette = settings.palette,
                onOpenSettings = { goTab("profile") },
                onOpenPlanned = { title, phase ->
                    val f = libraryTiles[title]
                    if (title == "Lied erstellen") nav.navigate("editor/new")
                    else if (title == "Fortschritt") nav.navigate("stats")
                    else if (title == "Eigene Noten importieren") nav.navigate("import")
                    else if (title == "Online-Suche") nav.navigate("online")
                    else if (title == "Genres entdecken") nav.navigate("genres")
                    else if (title == "Meine Aufnahmen") nav.navigate("recordings")
                    else if (title == "Meine Dateien") nav.navigate("files")
                    else if (title == "Tonleitern üben") nav.navigate("scales")
                    else if (title == "Weihnachtslieder") nav.navigate("library/${Uri.encode("GENRE:Weihnachtslieder")}/${Uri.encode(title)}")
                    else if (f != null) nav.navigate("library/$f/${Uri.encode(title)}")
                    else nav.navigate("planned/${Uri.encode(title)}/$phase")
                },
            )
        }
        composable("profile") { SettingsScreen(repo, settings, onBack = null, onOpenMic = { nav.navigate("mictest") }) }
        composable("settings") { SettingsScreen(repo, settings, onBack = { nav.popBackStack() }, onOpenMic = { nav.navigate("mictest") }) }
        composable("practice") { PracticeScreen(onOpen = { r -> nav.navigate(r) }) }
        composable("exercise/{id}") { e ->
            ExerciseSetupScreen(e.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() },
                onStart = { song, ladder -> ScaleSong.current = song; ScaleSong.ladder = ladder; nav.navigate("scalelearn") })
        }
        composable("ex-reading") { NoteReadingScreen(onBack = { nav.popBackStack() }) }
        composable("ex-ear") { EarTrainingScreen(onBack = { nav.popBackStack() }) }
        composable("ex-rhythm") { RhythmScreen(onBack = { nav.popBackStack() }) }
        composable("library/{filter}/{title}") { e ->
            LibraryScreen(
                title = e.arguments?.getString("title").orEmpty(),
                filter = e.arguments?.getString("filter").orEmpty(),
                onBack = { nav.popBackStack() },
                onOpenSong = { nav.navigate("song/${it.id}") },
                onEditSong = { nav.navigate("editor/${it.id}") },
                onOpenOnline = { q -> nav.navigate("online?q=${Uri.encode(q)}") },
            )
        }
        composable("song/{id}") { e ->
            val song = Library.find(e.arguments?.getString("id").orEmpty())
            if (song != null) SongScreen(song, settings, onBack = { nav.popBackStack() }, onLearn = { nav.navigate("learn/${song.id}") },
                onSearchImage = { nav.navigate("websearch/${song.id}") },
                onCompare = { file -> nav.navigate("compare/${Uri.encode(file)}/${song.id}/0") })
        }
        composable("websearch/{id}") { e -> WebSearchScreen(e.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() }) }
        composable("editor/{id}") { e ->
            EditorScreen(e.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
        }
        composable("import") { ImportScreen(onBack = { nav.popBackStack() }, onOpenSong = { nav.navigate("song/$it") }) }
        composable("mictest") { MicTestScreen(repo, settings, onBack = { nav.popBackStack() }) }
        composable("learn/{id}") { e ->
            val song = Library.find(e.arguments?.getString("id").orEmpty())
            ScaleSong.ladder = false
            if (song != null && song.notes.isNotEmpty()) LearnScreen(song, settings, onBack = { nav.popBackStack() }, onCompare = { file -> nav.navigate("compare/${Uri.encode(file)}/${song.id}/0") })
        }
        composable("online?q={q}", arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) { e ->
            OnlineScreen(initialQuery = e.arguments?.getString("q").orEmpty(), onBack = { nav.popBackStack() }, onOpenSong = { nav.navigate("song/$it") })
        }
        composable("stats") { StatsScreen() }
        composable("recordings") { RecordingsScreen(onBack = { nav.popBackStack() }, onCompare = { file, id, h -> nav.navigate("compare/${Uri.encode(file)}/$id/$h") },
            onTranscribe = { file -> nav.navigate("transcribe/${Uri.encode(file)}") }) }
        composable("transcribe/{file}") { e ->
            TranscribeScreen(e.arguments?.getString("file").orEmpty(), onBack = { nav.popBackStack() },
                onOpenEditor = { id -> nav.popBackStack(); nav.navigate("editor/$id") })
        }
        composable("compare/{file}/{songId}/{hands}") { e ->
            CompareScreen(
                fileName = e.arguments?.getString("file").orEmpty(), songId = e.arguments?.getString("songId").orEmpty(),
                handsCode = e.arguments?.getString("hands")?.toIntOrNull() ?: 0,
                onBack = { nav.popBackStack() }, onPractice = { nav.navigate("learn/$it") })
        }
        composable("scales") { ScalesScreen(onBack = { nav.popBackStack() }, onStart = { ScaleSong.current = it; ScaleSong.ladder = false; nav.navigate("scalelearn") }) }
        composable("scalelearn") { ScaleSong.current?.let { LearnScreen(it, settings, onBack = { nav.popBackStack() }) } }
        composable("files") { FilesScreen(onBack = { nav.popBackStack() }, onOpenSong = { nav.navigate("song/$it") }) }
        composable("genres") {
            GenresScreen(onBack = { nav.popBackStack() }, onOpenGenre = { g -> nav.navigate("library/${Uri.encode("GENRE:$g")}/${Uri.encode(g)}") })
        }
        composable("planned/{title}/{phase}") { e ->
            PlannedScreen(
                title = e.arguments?.getString("title").orEmpty(),
                phase = e.arguments?.getString("phase").orEmpty(),
                onBack = { nav.popBackStack() },
            )
        }
    }
    }
}
