package com.myvoice.app.domain

/** What a sorted piece of a dump is. Events are tasks that have a due time. */
enum class ItemKind { TASK, IDEA, NOTE, JOURNAL }

/** How a dump got into the app. */
enum class CaptureSource { TYPED, VOICE, ASSISTANT, WIDGET, SHARED }

/**
 * Where a dump is on its way from raw words to sorted items.
 * [FAILED] means sorting failed; the words themselves are always kept.
 */
enum class DumpStatus { CAPTURED, ORGANIZED, FAILED }
