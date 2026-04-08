package dev.privater.nitterdroid.core.model

// ported from nitter:src/types.nim (subset for timeline + profile)

data class User(
    val id: String = "",
    val username: String = "",
    val fullName: String = "",
    val bio: String = "",
    val profileImageUrl: String = "",
    val bannerUrl: String = "",
    val followers: Int = 0,
    val following: Int = 0,
    val tweetCount: Int = 0,
)

data class Tweet(
    val id: String = "",
    val text: String = "",
    val createdAt: String = "",
    val user: User? = null,
    val replyCount: Int = 0,
    val retweetCount: Int = 0,
    val likeCount: Int = 0,
    val pinned: Boolean = false,
    /** URL immagini (photo) da `extended_entities.media`. */
    val mediaPhotoUrls: List<String> = emptyList(),
    /** URL MP4 (video / animated_gif). */
    val mediaVideoMp4Urls: List<String> = emptyList(),
    /** True se almeno un media è `animated_gif`. */
    val hasAnimatedGif: Boolean = false,
    /** Testo community note se presente nel payload Graph. */
    val communityNote: String? = null,
)

data class Timeline(
    val tweets: List<Tweet> = emptyList(),
    val bottomCursor: String? = null,
    val beginning: Boolean = true,
)

data class Profile(
    val user: User,
    val tweets: Timeline,
    val pinned: Tweet? = null,
)

data class TwitterList(
    val id: String = "",
    val name: String = "",
    val memberCount: Int = 0,
    val description: String = "",
)
