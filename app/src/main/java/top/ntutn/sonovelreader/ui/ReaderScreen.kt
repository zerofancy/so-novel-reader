package top.ntutn.sonovelreader.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.ntutn.sonovelreader.data.ReaderLocator
import top.ntutn.sonovelreader.data.ReadingMode
import top.ntutn.sonovelreader.tts.TtsPlaybackStatus
import top.ntutn.sonovelreader.tts.progressAt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var controlsVisible by remember { mutableStateOf(true) }
    val controlsTransition = updateTransition(controlsVisible, label = "reader-controls")
    var showToc by remember { mutableStateOf(false) }
    var pendingFragment by remember { mutableStateOf<String?>(null) }
    var jumpToken by remember { mutableIntStateOf(0) }
    var panelTab by remember { mutableIntStateOf(0) }
    val tocListState = rememberLazyListState()
    val bookmarkListState = rememberLazyListState()
    var bookmarkSnapshot by remember { mutableStateOf<ReaderLocator?>(null) }
    var bookmarkTitle by remember { mutableStateOf("") }
    val view = LocalView.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = readerPalette(state.settings.theme)
    val playback = state.ttsPlayback
    val activeSentence = playback.activeSentence
        ?.takeIf { playback.bookId == state.parsedBook?.book?.id && playback.status in setOf(TtsPlaybackStatus.PLAYING, TtsPlaybackStatus.PAUSED) }
    var followSuspended by remember { mutableStateOf(false) }
    LaunchedEffect(playback.bookId, playback.status) {
        if (playback.status == TtsPlaybackStatus.PREPARING) followSuspended = false
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) onMessage("未授予通知权限，后台朗读控制可能不会显示在通知栏")
        viewModel.toggleTts()
    }
    val toggleTts = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            playback.status !in setOf(TtsPlaybackStatus.PLAYING, TtsPlaybackStatus.PREPARING)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.toggleTts()
        }
    }

    LaunchedEffect(playback.error) {
        playback.error?.let(onMessage)
    }

    DisposableEffect(state.settings.keepScreenOn, view) {
        val old = view.keepScreenOn
        view.keepScreenOn = state.settings.keepScreenOn
        onDispose { view.keepScreenOn = old }
    }
    DisposableEffect(controlsVisible, view) {
        val window = (view.context as android.app.Activity).window
        val controller = WindowInsetsControllerCompat(window, view)
        if (!controlsVisible) {
            controller.hide(WindowInsetsCompat.Type.statusBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
        onDispose {
            // 离开阅读界面时恢复状态栏
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.flushProgress()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.flushProgress()
        }
    }
    BackHandler {
        if (showToc) showToc = false else onBack()
    }

    bookmarkSnapshot?.let { snapshot ->
        val defaultName = bookmarkTitle.let { title ->
            title.substring(0, title.offsetByCodePoints(0, minOf(50, title.codePointCount(0, title.length))))
        }
        BookmarkNameDialog(defaultName, false, { bookmarkSnapshot = null },
            { viewModel.saveBookmark(it, snapshot, bookmarkTitle) }, onMessage)
    }

    val pageTurner = remember(viewModel) { ReaderPageTurner() }
    ReaderVolumeKeys(pageTurner,
        enabled = !controlsTransition.currentState && !controlsTransition.targetState &&
            !showToc && bookmarkSnapshot == null && !state.loading && !state.contentLoading &&
            state.error == null && state.parsedBook != null && state.locator != null && state.content != null,
        viewModel = viewModel, renderedState = state)
    CompositionLocalProvider(LocalReaderPageTurner provides pageTurner,
        LocalReaderFont provides (state.font?.family ?: androidx.compose.ui.text.font.FontFamily.Default)) {
    Box(Modifier.fillMaxSize().background(palette.background)) {
        when {
            state.loading || state.font == null -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = palette.foreground)
            state.error != null -> ReaderError(state.error.orEmpty(), viewModel::load, onBack, palette)
            state.parsedBook != null && state.locator != null && state.content != null -> {
                val book = state.parsedBook!!
                val locator = state.locator!!
                val renderedJumpToken = state.bookmarkJumpToken
                val renderedGeneration = state.layoutGeneration
                val content = state.content!!
                val restoreFraction = activeSentence?.takeIf {
                    !followSuspended && it.locator.chapterIndex == locator.chapterIndex
                }?.let { content.progressAt(it) } ?: locator.chapterFraction
                val chapter = book.chapters[locator.chapterIndex.coerceIn(book.chapters.indices)]
                val onPreviousChapter = {
                    followSuspended = true
                    pendingFragment = null
                    val preservePage = state.settings.readingMode != ReadingMode.SCROLL
                    if (!preservePage) jumpToken++
                    viewModel.goToChapter(locator.chapterIndex - 1, 1f, preservePage = preservePage)
                }
                val onNextChapter = {
                    followSuspended = true
                    pendingFragment = null
                    val preservePage = state.settings.readingMode != ReadingMode.SCROLL
                    if (!preservePage) jumpToken++
                    viewModel.goToChapter(locator.chapterIndex + 1, 0f, preservePage = preservePage)
                }

                LaunchedEffect(activeSentence?.locator, content, locator.chapterIndex, followSuspended) {
                    val sentence = activeSentence ?: return@LaunchedEffect
                    if (followSuspended) {
                        // 智能让出：等朗读进度追上用户当前阅读位置再恢复自动跟随
                        if (sentence.locator.chapterIndex == locator.chapterIndex &&
                            content.progressAt(sentence) >= locator.chapterFraction
                        ) {
                            followSuspended = false
                        }
                        return@LaunchedEffect
                    }
                    when {
                        sentence.locator.chapterIndex != locator.chapterIndex ->
                            viewModel.goToChapter(sentence.locator.chapterIndex, 0f)
                        else -> viewModel.updateFraction(content.progressAt(sentence))
                    }
                }

                // A new state holder isolates callbacks from obsolete content/settings/jumps.
                val displayInfo = remember(book.book.id, content, chapter.href, state.settings, jumpToken, state.bookmarkJumpToken) {
                    mutableStateOf<ReaderDisplayInfo?>(null)
                }
                val onDisplayInfo = remember(displayInfo) { { info: ReaderDisplayInfo -> displayInfo.value = info } }
                val displayChapterIndex = (locator.chapterIndex + (displayInfo.value?.chapterOffset ?: 0))
                    .coerceIn(book.chapters.indices)
                val displayTitle = book.chapters[displayChapterIndex].title.ifBlank { "第 ${displayChapterIndex + 1} 章" }
                androidx.compose.runtime.key(state.font?.cacheKey) {
                ReaderInfoLayout(
                    visible = !controlsTransition.currentState && !controlsTransition.targetState,
                    chapterTitle = displayTitle,
                    scrolling = state.settings.readingMode == ReadingMode.SCROLL,
                    info = displayInfo.value,
                    palette = palette,
                    chapterTitles = (-1..1).mapNotNull { offset ->
                        val index = locator.chapterIndex + offset
                        book.chapters.getOrNull(index)?.let { offset to it.title.ifBlank { "第 ${index + 1} 章" } }
                    }.toMap(),
                ) {
                    when (state.settings.readingMode) {
                        ReadingMode.SCROLL ->
                        VerticalReader(
                            onDisplayInfo = onDisplayInfo,
                            content = content,
                            settings = state.settings,
                            palette = palette,
                            chapterTitle = chapter.title,
                            initialFraction = restoreFraction,
                            fragment = pendingFragment,
                            jumpToken = jumpToken + state.bookmarkJumpToken,
                            hasPreviousChapter = locator.chapterIndex > 0,
                            hasNextChapter = locator.chapterIndex < book.chapters.lastIndex,
                            onToggleControls = { controlsVisible = !controlsVisible },
                            onProgress = { fraction ->
                                viewModel.updateReaderFraction(fraction, locator.chapterHref, renderedJumpToken, renderedGeneration)
                            },
                            onFragmentConsumed = { pendingFragment = null },
                            onPreviousChapter = onPreviousChapter,
                            onNextChapter = onNextChapter,
                            activeSentence = if (followSuspended) null else activeSentence?.locator,
                            onManualNavigation = { followSuspended = true },
                        )
                        ReadingMode.PAGED ->
                            PagedReader(
                            onDisplayInfo = onDisplayInfo,
                            chapterKey = chapter.href,
                            navigationEnabled = !state.contentLoading,
                            previousChapter = state.previousChapter,
                            nextChapter = state.nextChapter,
                            content = content,
                            settings = state.settings,
                            palette = palette,
                            chapterTitle = chapter.title,
                            initialFraction = restoreFraction,
                            fragment = pendingFragment,
                            jumpToken = jumpToken + state.bookmarkJumpToken,
                            hasPreviousChapter = locator.chapterIndex > 0,
                            hasNextChapter = locator.chapterIndex < book.chapters.lastIndex,
                            onToggleControls = { controlsVisible = !controlsVisible },
                            onProgress = { fraction ->
                                viewModel.updateReaderFraction(fraction, locator.chapterHref, renderedJumpToken, renderedGeneration)
                            },
                            onFragmentConsumed = { pendingFragment = null },
                            onPreviousChapter = onPreviousChapter,
                            onNextChapter = onNextChapter,
                            activeSentence = if (followSuspended) null else activeSentence?.locator,
                            onManualNavigation = { followSuspended = true },
                        )
                        ReadingMode.FLIP ->
                            FlipReader(
                            onDisplayInfo = onDisplayInfo,
                            chapterKey = chapter.href,
                            navigationEnabled = !state.contentLoading,
                            previousChapter = state.previousChapter,
                            nextChapter = state.nextChapter,
                            content = content,
                            settings = state.settings,
                            palette = palette,
                            chapterTitle = chapter.title,
                            initialFraction = restoreFraction,
                            fragment = pendingFragment,
                            jumpToken = jumpToken + state.bookmarkJumpToken,
                            hasPreviousChapter = locator.chapterIndex > 0,
                            hasNextChapter = locator.chapterIndex < book.chapters.lastIndex,
                            onToggleControls = { controlsVisible = !controlsVisible },
                            onProgress = { fraction ->
                                viewModel.updateReaderFraction(fraction, locator.chapterHref, renderedJumpToken, renderedGeneration)
                            },
                            onFragmentConsumed = { pendingFragment = null },
                            onPreviousChapter = onPreviousChapter,
                            onNextChapter = onNextChapter,
                            activeSentence = if (followSuspended) null else activeSentence?.locator,
                            onManualNavigation = { followSuspended = true },
                        )
                    }
                }

                }
                controlsTransition.AnimatedVisibility(visible = { it }, modifier = Modifier.align(Alignment.TopCenter)) {
                    Surface(color = palette.background, tonalElevation = 3.dp, shadowElevation = 3.dp) {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(book.book.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        chapter.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            navigationIcon = {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回书架")
                                }
                            },
                            actions = {
                                IconButton(enabled = !state.contentLoading, onClick = {
                                    bookmarkSnapshot = locator
                                    bookmarkTitle = chapter.title.ifBlank { "第 ${locator.chapterIndex + 1} 章" }
                                }) { Icon(Icons.Default.BookmarkAdd, contentDescription = "添加书签") }
                                IconButton(onClick = { showToc = true }) {
                                    Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "目录")
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = palette.background,
                                titleContentColor = palette.foreground,
                                navigationIconContentColor = palette.foreground,
                                actionIconContentColor = palette.foreground,
                            ),
                        )
                    }
                }

                controlsTransition.AnimatedVisibility(visible = { it }, modifier = Modifier.align(Alignment.BottomCenter)) {
                    BottomAppBar(
                        modifier = Modifier.navigationBarsPadding(),
                        containerColor = palette.background,
                        contentColor = palette.foreground,
                    ) {
                        IconButton(
                            onClick = onPreviousChapter,
                            enabled = locator.chapterIndex > 0,
                        ) { Icon(Icons.Default.ChevronLeft, contentDescription = "上一章") }
                        Spacer(Modifier.weight(1f))
                        Text("${locator.chapterIndex + 1} / ${book.chapters.size}", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = {
                            viewModel.flushProgress()
                            viewModel.setMode(
                                when (state.settings.readingMode) {
                                    ReadingMode.SCROLL -> ReadingMode.PAGED
                                    ReadingMode.PAGED -> ReadingMode.FLIP
                                    ReadingMode.FLIP -> ReadingMode.SCROLL
                                }
                            )
                        }) {
                            Icon(
                                when (state.settings.readingMode) {
                                    ReadingMode.SCROLL -> Icons.Default.SwapVert
                                    ReadingMode.PAGED -> Icons.Default.SwapHoriz
                                    ReadingMode.FLIP -> Icons.AutoMirrored.Filled.MenuBook
                                },
                                contentDescription = "切换阅读方式",
                            )
                        }
                        IconButton(onClick = toggleTts) {
                            if (playback.bookId == book.book.id && playback.status == TtsPlaybackStatus.PREPARING) {
                                CircularProgressIndicator(Modifier.width(22.dp).height(22.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    if (playback.bookId == book.book.id && playback.status == TtsPlaybackStatus.PLAYING) {
                                        Icons.Default.Pause
                                    } else {
                                        Icons.Default.PlayArrow
                                    },
                                    contentDescription = if (playback.status == TtsPlaybackStatus.PLAYING) "暂停朗读" else "开始朗读",
                                )
                            }
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, contentDescription = "阅读设置")
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = onNextChapter,
                            enabled = locator.chapterIndex < book.chapters.lastIndex,
                        ) { Icon(Icons.Default.ChevronRight, contentDescription = "下一章") }
                    }
                }

                if (showToc) {
                    ReaderCatalogSheet(onDismissRequest = { showToc = false }) {
                        val currentTocIndex = book.toc.indexOfFirst { it.href == chapter.href }

                        LaunchedEffect(showToc, panelTab) {
                            if (showToc && panelTab == 0 && currentTocIndex >= 0) {
                                tocListState.scrollToItem(currentTocIndex)
                            }
                        }

                        if (state.contentLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        TabRow(selectedTabIndex = panelTab) {
                            Tab(selected = panelTab == 0, onClick = { panelTab = 0 }, text = { Text("目录") })
                            Tab(selected = panelTab == 1, onClick = { panelTab = 1 }, text = { Text("书签") })
                        }
                        if (panelTab == 1) {
                            Box(Modifier.fillMaxWidth().weight(1f)) {
                                BookmarkList(state, bookmarkListState, viewModel, onJump = { bookmark ->
                                    followSuspended = true
                                    pendingFragment = null
                                    viewModel.jumpToBookmark(bookmark) { error ->
                                        if (error == null) showToc = false else onMessage(error)
                                    }
                                }, onMessage = onMessage)
                            }
                        } else if (book.toc.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f)) {
                                Text("这本书没有提供目录", Modifier.padding(24.dp))
                            }
                        } else {
                            LazyColumn(Modifier.fillMaxWidth().weight(1f), state = tocListState) {
                                items(book.toc) { item ->
                                    TocRow(
                                        item = item,
                                        selected = item.href == chapter.href,
                                        onClick = {
                                            val index = book.chapters.indexOfFirst { it.href == item.href }
                                            if (index >= 0) {
                                                followSuspended = true
                                                pendingFragment = item.fragment
                                                jumpToken++
                                                viewModel.goToChapter(index, 0f)
                                                showToc = false
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            state.contentLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = palette.foreground)
        }
    }
    }
}
