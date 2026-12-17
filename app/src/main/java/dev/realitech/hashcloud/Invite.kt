package dev.realitech.hashcloud

import dev.realitech.hashcloud.data.CloudRepository
import java.net.URI
import java.net.URISyntaxException
import java.net.URLEncoder

/** Invite links: a web page under [BuildConfig.LEGAL_BASE_URL] that hands over to `hashcloud://join/<name>`. */
object Invite {
    const val SCHEME = "hashcloud"
    const val HOST = "join"

    /** Link to docs/join.html for [name]. Carries the name only; a password is never part of it. */
    fun url(baseUrl: String, name: String): String =
        baseUrl.trimEnd('/') + "/join.html?tag=" + URLEncoder.encode(name, "UTF-8")

    /** The normalized hashtag name in a `hashcloud://join/<name>` link, or null for anything else. */
    fun nameFrom(link: String?): String? {
        val uri = try {
            URI(link ?: return null)
        } catch (e: URISyntaxException) {
            return null
        }
        if (!SCHEME.equals(uri.scheme, ignoreCase = true) || !HOST.equals(uri.host, ignoreCase = true)) return null
        val name = uri.path?.removePrefix("/")?.removeSuffix("/") ?: return null
        return CloudRepository.normalizeName(name)
    }
}
