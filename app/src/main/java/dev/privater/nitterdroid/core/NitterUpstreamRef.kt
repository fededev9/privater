package dev.privater.nitterdroid.core

/**
 * Pinned upstream for ports. Update when rebasing against [zedeus/nitter](https://github.com/zedeus/nitter).
 * Convention: new engine modules cite `// ported from nitter:src/<file>.nim` at the top.
 */
object NitterUpstreamRef {
    const val REPO_URL = "https://github.com/zedeus/nitter"
    /** Set to a commit SHA when you lock a port revision; empty means track `master` informally. */
    const val PINNED_COMMIT: String = ""
    const val DEFAULT_BRANCH = "master"
}
