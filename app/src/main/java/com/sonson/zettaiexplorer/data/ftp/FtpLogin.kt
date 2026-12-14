package com.sonson.zettaiexplorer.data.ftp

const val FtpUser = "zettai"

/** Who may come in. An empty [password] asks for one made anew at each start. */
data class FtpLogin(val user: String = FtpUser, val password: String = "")

const val FtpMinPassword = 6

/** Printable ASCII only: clients do not agree on how to send anything else. */
private fun String.isPlain(allowSpaces: Boolean) = all { it.code in (if (allowSpaces) 32 else 33)..126 }

/** "anonymous" is what clients send when they were given no name. */
fun isFtpUserValid(user: String): Boolean = user.length in 1..32 && user.isPlain(allowSpaces = false) && !user.equals("anonymous", ignoreCase = true)

fun isFtpPasswordValid(password: String): Boolean = password.isEmpty() || (password.length in FtpMinPassword..64 && password.isPlain(allowSpaces = true))
