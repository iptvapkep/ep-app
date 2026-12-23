package com.nuevaiptv.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*

/** Explorar películas / series: búsqueda + filtros (género, streaming, país) + orden. */
@Composable
fun ExploreScreen(vm: AppViewModel, kind: Kind, pre: Group? = null) {
    val movie = kind == Kind.MOVIE
    val groups = if (movie) vm.movieGroups else vm.seriesGroups
    val all = if (movie) vm.movies else vm.series
    var q by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf<Group?>(pre?.takeIf { it.kind == GroupKind.GENRE }) }
    var plat by remember { mutableStateOf<Group?>(pre?.takeIf { it.kind == GroupKind.PLATFORM }) }
    var country by remember { mutableStateOf<Group?>(pre?.takeIf { it.kind == GroupKind.COUNTRY }) }
    var order by remember { mutableStateOf(0) }
    var dlg by remember { mutableStateOf<GroupKind?>(null) }
    var dlgOrder by remember { mutableStateOf(false) }
    val orders = listOf(t("Año (más nuevas primero)", "Year (newest first)"), t("Recién agregadas", "Recently added"), t("Mejor valoradas", "Top rated"), "A-Z")
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { firstFocus.requestFocus() }
    }

    val resultN by produceState<List<Media>?>(null, all, q, genre, plat, country, order) {
        if (q.isNotEmpty()) kotlinx.coroutines.delay(250)
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val words = Taxonomy.norm(q).split(" ").filter { it.isNotBlank() }
            var base: List<Media> = all
            val sets = listOfNotNull(genre, plat, country).map { g -> g.items.map { it.key }.toHashSet() }
            if (sets.isNotEmpty()) base = base.filter { m -> sets.all { m.key in it } }
            if (words.isNotEmpty()) base = base.filter { m -> val n = vm.normName(m); words.all { n.contains(it) } }
            when (order) {
                1 -> base.sortedByDescending { it.added }
                2 -> base.sortedByDescending { it.rating }
                3 -> base.sortedBy { it.name.lowercase() }
                else -> base.sortedWith(compareByDescending<Media> { m -> m.year?.take(4)?.toIntOrNull() ?: 0 }.thenByDescending { it.added })
            }.uniq()
        }
    }

    val result = resultN ?: emptyList()
    val ph = LocalPhone.current
    Column(Modifier.fillMaxSize().padding(top = if (ph) 12.dp else 28.dp)) {
        Row(Modifier.padding(horizontal = Dim.pad2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (ph) 12.dp else 28.dp)) {
            Focusable({ vm.pop() }, Modifier.size(if (ph) 44.dp else 60.dp), CircleShape, Color(0x3315151A), 1.06f) { _ ->
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.ArrowBackIosNew, t("Atrás", "Back"), Modifier.align(Alignment.Center).size(if (ph) 18.dp else 24.dp), tint = Color.White)
            }
            Text(if (movie) t("Explorar películas", "Explore movies") else t("Explorar series", "Explore series"), color = Pal.text, fontSize = if (ph) 20.sp else 30.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            Row(Modifier.widthIn(max = if (ph) 190.dp else 560.dp).weight(if (ph) 1f else 0.9f, fill = false).height(if (ph) 44.dp else 64.dp).border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(50)).padding(horizontal = if (ph) 12.dp else 24.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Search, null, Modifier.size(if (ph) 20.dp else 28.dp), tint = Color.White)
                Box(Modifier.weight(1f)) {
                    if (q.isEmpty()) Text(t("Título, actor, género o idea", "Title, actor, genre or idea"), color = Pal.dim, fontSize = if (ph) 13.sp else 18.sp, maxLines = 1)
                    BasicTextField(q, { q = it }, singleLine = true, textStyle = TextStyle(color = Pal.text, fontSize = if (ph) 14.sp else 18.sp), cursorBrush = SolidColor(Pal.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(if (ph) 10.dp else 22.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = Dim.pad2), horizontalArrangement = Arrangement.spacedBy(if (ph) 8.dp else 14.dp)) {
            item { Pill(t("Géneros", "Genres") + (genre?.let { " · " + it.title } ?: "") + "  ▾", genre != null, { dlg = GroupKind.GENRE }, Modifier.focusRequester(firstFocus)) }
            item { Pill("Streaming" + (plat?.let { " · " + it.title } ?: "") + "  ▾", plat != null, { dlg = GroupKind.PLATFORM }) }
            item { Pill(t("Países", "Countries") + (country?.let { " · " + it.title } ?: "") + "  ▾", country != null, { dlg = GroupKind.COUNTRY }) }
            item { Pill(t("Orden: ", "Sort: ") + orders[order] + "  ▾", false, { dlgOrder = true }) }
        }
        Row(Modifier.padding(horizontal = Dim.pad2, vertical = if (ph) 8.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOfNotNull(genre to 0, plat to 1, country to 2).filter { it.first != null }.forEach { (g, i) ->
                    item {
                        Focusable({ when (i) { 0 -> genre = null; 1 -> plat = null; else -> country = null } }, Modifier, RoundedCornerShape(50), Pal.accent, 1.04f, idleBorder = false) { _ ->
                            Text(g!!.title + "  ✕", Modifier.padding(horizontal = 18.dp, vertical = if (ph) 6.dp else 9.dp), color = Color.White, fontSize = if (ph) 13.sp else 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
            Text(fmtN(result.size) + " " + (if (movie) t("películas", "movies") else t("series", "series")), color = Pal.dim, fontSize = if (ph) 13.sp else 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        if (resultN == null) SkeletonGrid(Modifier.weight(1f).padding(horizontal = Dim.pad2))
        else if (result.isEmpty()) Text(t("Sin resultados.", "No results."), Modifier.padding(Dim.pad2), color = Pal.dim)
        else LazyVerticalGrid(GridCells.Adaptive(if (ph) 108.dp else 150.dp), Modifier.weight(1f).padding(horizontal = Dim.pad2), horizontalArrangement = Arrangement.spacedBy(if (ph) 10.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (ph) 12.dp else 16.dp), contentPadding = PaddingValues(bottom = 96.dp, top = 6.dp, start = 4.dp, end = 4.dp)) {
            items(result.size, key = { result[it].key }) { i -> Poster(result[i], { vm.push(Route.Detail(result[i])) }, watched = result[i].key in vm.watched, fill = true) }
        }
    }

    dlg?.let { k ->
        val opts = groups.filter { it.kind == k }
        ChoiceDialog(when (k) { GroupKind.GENRE -> t("Géneros", "Genres"); GroupKind.PLATFORM -> "Streaming"; else -> t("Países", "Countries") },
            listOf(t("Todos", "All")) + opts.map { (it.flag?.let { f -> "$f " } ?: "") + it.title + "  (${it.items.size})" },
            { idx ->
                val g = if (idx == 0) null else opts[idx - 1]
                when (k) { GroupKind.GENRE -> genre = g; GroupKind.PLATFORM -> plat = g; else -> country = g }
                dlg = null
            }, { dlg = null })
    }
    if (dlgOrder) ChoiceDialog(t("Ordenar por", "Sort by"), orders, { order = it; dlgOrder = false }, { dlgOrder = false })
}

@Composable
fun ChoiceDialog(title: String, options: List<String>, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(options) {
        if (options.isNotEmpty()) {
            withFrameNanos { }
            runCatching { fr.requestFocus() }
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).background(Pal.surface, RoundedCornerShape(16.dp)).padding(16.dp)) {
            Text(title, color = Pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(options.size) { i ->
                    val mod = if (i == 0) Modifier.fillMaxWidth().focusRequester(fr) else Modifier.fillMaxWidth()
                    Focusable({ onPick(i) }, mod, RoundedCornerShape(10.dp), Pal.bg, 1.0f) { _ ->
                        Text(options[i], Modifier.padding(horizontal = 14.dp, vertical = 12.dp), color = Pal.text, fontSize = 15.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
