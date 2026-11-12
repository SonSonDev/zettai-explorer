package com.sonson.zettaiexplorer.ui.text

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.text.EditableText
import com.sonson.zettaiexplorer.data.text.TextFileEditor
import com.sonson.zettaiexplorer.data.text.TextLoad
import com.sonson.zettaiexplorer.data.text.TextSave
import com.sonson.zettaiexplorer.data.text.TextSaveFailure
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TextEditState {
    data object Loading : TextEditState
    data object TooBig : TextEditState
    data object Binary : TextEditState
    data object Unreadable : TextEditState
    data class Editing(
        val text: String,
        val changed: Boolean,
        val saving: Boolean = false,
        val failure: TextSaveFailure? = null,
        /** Set once the file is written: the screen reports it and closes. */
        val saved: Boolean = false,
    ) : TextEditState
}

class TextEditViewModel(private val path: String, private val editor: TextFileEditor) : ViewModel() {
    private val mutableState = MutableStateFlow<TextEditState>(TextEditState.Loading)
    val state: StateFlow<TextEditState> = mutableState.asStateFlow()

    private var doc: EditableText? = null

    init {
        viewModelScope.launch {
            mutableState.value = when (val load = editor.load(path)) {
                is TextLoad.Loaded -> {
                    doc = load.doc
                    TextEditState.Editing(load.doc.text, changed = false)
                }
                TextLoad.TooBig -> TextEditState.TooBig
                TextLoad.Binary -> TextEditState.Binary
                TextLoad.Unreadable -> TextEditState.Unreadable
            }
        }
    }

    fun onTextChange(text: String) = mutableState.update { s ->
        if (s is TextEditState.Editing && !s.saving) s.copy(text = text, changed = text != doc?.text, failure = null) else s
    }

    fun save() {
        val current = mutableState.value as? TextEditState.Editing ?: return
        val original = doc ?: return
        if (!current.changed || current.saving) return
        mutableState.value = current.copy(saving = true, failure = null)
        viewModelScope.launch {
            mutableState.update { s ->
                if (s !is TextEditState.Editing) s else when (val result = editor.save(path, original, current.text)) {
                    TextSave.Saved -> s.copy(saving = false, saved = true)
                    is TextSave.Failed -> s.copy(saving = false, failure = result.reason)
                }
            }
        }
    }
}
