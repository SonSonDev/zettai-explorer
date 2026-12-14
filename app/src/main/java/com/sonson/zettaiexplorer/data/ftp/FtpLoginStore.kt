package com.sonson.zettaiexplorer.data.ftp

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KeyStoreName = "AndroidKeyStore"
private const val KeyAlias = "zettai.ftp"
private const val Transformation = "AES/GCM/NoPadding"
private const val IvBytes = 12

/**
 * The chosen FTP login. The password is only ever stored encrypted, with a key that stays in the Android Keystore (the
 * system's safe: the app can use the key, never read it). A value that cannot be opened counts as no password.
 */
class FtpLoginStore(private val settings: SettingsStore, private val io: CoroutineDispatcher) {
    val login: Flow<FtpLogin> = settings.ftpLogin
        .map { (user, sealed) -> FtpLogin(user ?: FtpUser, sealed?.let(::open).orEmpty()) }
        .flowOn(io)

    suspend fun save(login: FtpLogin) = withContext(io) {
        settings.setFtpLogin(login.user, login.password.takeIf { it.isNotEmpty() }?.let(::seal))
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KeyStoreName).apply { load(null) }
        (store.getKey(KeyAlias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KeyStoreName).apply {
            init(
                KeyGenParameterSpec.Builder(KeyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()
    }

    private fun seal(text: String): String {
        val cipher = Cipher.getInstance(Transformation).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()))
    }

    private fun open(sealed: String): String? = runCatching {
        val bytes = Base64.getDecoder().decode(sealed)
        val cipher = Cipher.getInstance(Transformation)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IvBytes))
        cipher.doFinal(bytes, IvBytes, bytes.size - IvBytes).decodeToString()
    }.getOrNull()
}
