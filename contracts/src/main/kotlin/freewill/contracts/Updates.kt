package freewill.contracts

/** A newer version of this app: where its APK is, how big it is, and the SHA-256 fingerprint it must have. */
data class Release(val version: String, val link: String, val bytes: Long, val print: String)

/** The question whether to take [release]. [percent] says how much of it is here, once the person wants it; [problem] what went wrong. */
data class Update(val release: Release, val percent: Int? = null, val problem: String = "")
