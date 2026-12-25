package com.myvoice.app.ui.components

import android.content.Context
import android.content.Intent
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.ui.detail.toShareText

/** A whole dump as plain text, in the language of the app. */
fun DumpWithItems.shareText(context: Context): String =
    toShareText(dueName = { fullDueText(context, it) }, kindName = { context.getString(it.label) })

fun List<ItemEntity>.shareText(context: Context): String =
    toShareText(dueName = { fullDueText(context, it) }, kindName = { context.getString(it.label) })

/** Lets the owner pick an app to send [text] to. */
fun Context.share(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
}
