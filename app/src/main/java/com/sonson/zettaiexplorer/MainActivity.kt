package com.sonson.zettaiexplorer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sonson.zettaiexplorer.ui.AppRoot
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.videoeditor.VideoEditorViewModel
import com.sonson.zettaiexplorer.ui.editor.ImageEditorViewModel
import com.sonson.zettaiexplorer.ui.gallery.GalleryViewModel
import com.sonson.zettaiexplorer.ui.browser.BrowserViewModel
import com.sonson.zettaiexplorer.ui.permission.PermissionGate
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import com.sonson.zettaiexplorer.ui.rules.RulesViewModel
import com.sonson.zettaiexplorer.ui.settings.SettingsViewModel
import com.sonson.zettaiexplorer.ui.trash.TrashViewModel
import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerViewModel
import kotlinx.coroutines.Dispatchers

/** Single Activity: only hosts the theme and the screens (think of it as the `index.html` of the app). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ZettaiExplorerApp).container
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = viewModelFactory { initializer { SettingsViewModel(container.settings, container.exclusions, container.volumes, container.fileSource, container.appScope, Dispatchers.IO) } },
            )
            // Nothing is drawn until the stored choice is known, so the first frame is never in the wrong theme.
            val appearance by settingsViewModel.appearance.collectAsStateWithLifecycle()
            val chosen = appearance ?: return@setContent
            ZettaiExplorerTheme(chosen) {
                PermissionGate {
                    val viewModel: BrowserViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                BrowserViewModel(
                                    container.fileSource,
                                    container.fileOperations,
                                    container.appScope,
                                    container.storageRoot,
                                    container.pasteRunner,
                                    container.operationTracker,
                                    container.volumes,
                                    container.favourites,
                                    container.tags,
                                    container.rules,
                                    container.exclusions,
                                    Dispatchers.IO,
                                )
                            }
                        },
                    )
                    val trashViewModel: TrashViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { TrashViewModel(container.fileOperations, container.appScope) }
                        },
                    )
                    val rulesViewModel: RulesViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                RulesViewModel(
                                    container.rules,
                                    container.ruleRunner,
                                    container.volumes,
                                    container.operationTracker,
                                    container.appScope,
                                    Dispatchers.IO,
                                )
                            }
                        },
                    )
                    val galleryViewModel: GalleryViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                GalleryViewModel(
                                    container.mediaIndex,
                                    container.exclusions,
                                    container.favourites,
                                    container.tags,
                                    container.fileOperations,
                                    container.collections,
                                    container.volumes,
                                    container.fileSource,
                                    container.settings,
                                    container.appScope,
                                    Dispatchers.IO,
                                )
                            }
                        },
                    )
                    AppRoot(
                        browser = viewModel,
                        gallery = galleryViewModel,
                        trash = trashViewModel,
                        rules = rulesViewModel,
                        transfer = container.dataTransfer,
                        settings = settingsViewModel,
                        newImageEditor = { path ->
                            ImageEditorViewModel(
                                path, container.imageEditor, container.fileOperations, container.mediaIndex, container.appScope,
                                container.forgetPictures,
                            )
                        },
                        newVideoEditor = { path ->
                            VideoEditorViewModel(path, { file -> container.mediaDetails.read(file, FileType.Video) }, container.videoStarter)
                        },
                        newMediaViewer = { entries ->
                            MediaViewerViewModel(
                                container.fileOperations, container.favourites, container.tags, container.appScope, container.forgetPictures, container.mediaDetails,
                            )
                                .also { it.open(entries) }
                        },
                    )
                }
            }
        }
    }
}
