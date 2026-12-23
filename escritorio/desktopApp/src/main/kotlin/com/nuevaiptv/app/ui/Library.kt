package com.nuevaiptv.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*

/** "Mi espacio": Mi lista (favoritos), Continuar viendo y Historial de lo ya visto, en un solo lugar. */
@Composable
fun LibraryScreen(vm: AppViewModel) {
    val ph = LocalPhone.current
    var tab by remember { mutableIntStateOf(0) }
    val fav = vm.favMedia()
    val cont = vm.continueWatching().filter { it.fraction < 0.97f }
    val seen = remember(vm.watched, vm.movies, vm.series) { if (vm.watched.isEmpty()) emptyList() else (vm.movies + vm.series).filter { it.key in vm.watched } }
    val labels = listOf(t("Mi lista", "My list") to fav.size, t("Continuar viendo", "Continue watching") to cont.size, t("Historial", "History") to seen.size)
    val firstFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; runCatching { firstFocus.requestFocus() } }
    Column(Modifier.fillMaxSize().padding(top = if (ph) 12.dp else 28.dp)) {
        Row(Modifier.padding(horizontal = Dim.pad2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (ph) 12.dp else 28.dp)) {
            Focusable({ vm.pop() }, Modifier.size(if (ph) 44.dp else 60.dp), CircleShape, Color(0x3315151A), 1.06f) { _ ->
                Icon(Icons.Rounded.ArrowBackIosNew, t("Atrás", "Back"), Modifier.align(Alignment.Center).size(if (ph) 18.dp else 24.dp), tint = Color.White)
            }
            Text(t("Mi espacio", "My space"), color = Pal.text, fontSize = if (ph) 22.sp else 30.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Spacer(Modifier.height(if (ph) 12.dp else 22.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = Dim.pad2), horizontalArrangement = Arrangement.spacedBy(if (ph) 8.dp else 14.dp)) {
            items(labels.size) { i ->
                Pill(labels[i].first + "  " + labels[i].second, tab == i, { tab = i }, if (i == 0) Modifier.focusRequester(firstFocus) else Modifier)
            }
        }
        Spacer(Modifier.height(if (ph) 12.dp else 20.dp))
        val items: List<Pair<Media, Float>> = when (tab) {
            0 -> fav.map { it to (vm.progress[it.key]?.fraction ?: 0f) }
            1 -> cont.mapNotNull { p -> vm.mediaOf(p)?.let { it to p.fraction } }
            else -> seen.map { it to 0f }
        }
        if (items.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(when (tab) { 0 -> t("Aún no tienes favoritos", "No favorites yet"); 1 -> t("Nada por continuar", "Nothing to continue"); else -> t("Todavía no has visto nada", "You haven't watched anything yet") },
                    color = Pal.text, fontSize = if (ph) 18.sp else 22.sp, fontWeight = FontWeight.Bold)
                Text(when (tab) { 0 -> t("Abre un título y toca \"Favorito\" para guardarlo aquí.", "Open a title and tap \"Favorite\" to save it here."); 1 -> t("Lo que empieces a ver aparecerá aquí para retomarlo.", "What you start watching will show up here."); else -> t("Lo que termines de ver quedará registrado aquí.", "What you finish watching is listed here.") },
                    color = Pal.dim, fontSize = if (ph) 13.sp else 16.sp)
            }
        } else LazyVerticalGrid(GridCells.Adaptive(if (ph) 108.dp else 150.dp), Modifier.weight(1f).padding(horizontal = Dim.pad2),
            horizontalArrangement = Arrangement.spacedBy(if (ph) 10.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (ph) 12.dp else 16.dp),
            contentPadding = PaddingValues(bottom = 96.dp, top = 6.dp, start = 4.dp, end = 4.dp)) {
            items(items.size, key = { items[it].first.key + tab }) { i ->
                val (m, pr) = items[i]
                Poster(m, { vm.push(Route.Detail(m)) }, progress = if (tab == 1) pr else 0f, watched = tab != 2 && m.key in vm.watched, fill = true)
            }
        }
    }
}
