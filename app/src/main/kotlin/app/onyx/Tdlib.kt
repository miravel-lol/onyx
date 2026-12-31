package app.onyx

import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi

/** Loads the native library and asks it for its version. Needs no account or API keys. */
fun tdlibVersion(): String =
    (Client.execute(TdApi.GetOption("version")) as TdApi.OptionValueString).value
