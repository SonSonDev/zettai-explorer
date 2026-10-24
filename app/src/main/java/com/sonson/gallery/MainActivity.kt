package com.sonson.gallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sonson.gallery.ui.AppRoot
import com.sonson.gallery.ui.browser.BrowserViewModel
import com.sonson.gallery.ui.permission.PermissionGate
import com.sonson.gallery.ui.theme.GalleryTheme
import com.sonson.gallery.ui.trash.TrashViewModel

/** Single Activity: only hosts the theme and the screens (think of it as the `index.html` of the app). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as GalleryApp).container
        setContent {
            GalleryTheme {
                PermissionGate {
                    val viewModel: BrowserViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                BrowserViewModel(
                                    container.fileSource,
                                    container.fileOperations,
                                    container.appScope,
                                    container.storageRoot,
                                )
                            }
                        },
                    )
                    val trashViewModel: TrashViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { TrashViewModel(container.fileOperations, container.appScope) }
                        },
                    )
                    AppRoot(viewModel, trashViewModel)
                }
            }
        }
    }
}
