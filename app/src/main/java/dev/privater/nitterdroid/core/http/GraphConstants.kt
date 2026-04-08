package dev.privater.nitterdroid.core.http

// ported from nitter:src/consts.nim

object GraphConstants {

    const val CONSUMER_KEY = "3nVuSoBZnx6U4vzUxf5w"
    const val CONSUMER_SECRET = "Bcs59EFbbsdF6Sl9Ng71smgStWEGwXXKSjYvPVt7qys"
    const val BEARER = "Bearer AAAAAAAAAAAAAAAAAAAAANRILgAAAAAAnNwIzUejRCOuH5E6I8xnZz4puTs%3D1Zv7ttfk8LF81IUq16cHjhLTvJu4FA33AGWWjCpTnA"
    const val BEARER2 = "Bearer AAAAAAAAAAAAAAAAAAAAAFXzAwAAAAAAMHCxpeSDG1gLNLghVe8d74hl6k4%3DRUMF4xAQLsbeBhTSRrCiQpJtxoGWeyHrDb5te2jpGskWDFW82F"

    const val GRAPH_USER = "-oaLodhGbbnzJBACb1kk2Q/UserByScreenName"
    const val GRAPH_USER_V2 = "WEoGnYB0EG1yGwamDCF6zg/UserResultByScreenNameQuery"
    const val GRAPH_USER_BY_ID = "VN33vKXrPT7p35DgNR27aw/UserResultByIdQuery"
    const val GRAPH_USER_TWEETS_V2 = "6QdSuZ5feXxOadEdXa4XZg/UserWithProfileTweetsQueryV2"
    const val GRAPH_USER_TWEETS_AND_REPLIES_V2 = "BDX77Xzqypdt11-mDfgdpQ/UserWithProfileTweetsAndRepliesQueryV2"
    /** Stesso documento Graph usato per cookie e guest per risposte nel profilo. */
    const val GRAPH_USER_TWEETS_AND_REPLIES = GRAPH_USER_TWEETS_AND_REPLIES_V2
    const val GRAPH_USER_MEDIA = "36oKqyQ7E_9CmtONGjJRsA/UserMedia"
    const val GRAPH_USER_MEDIA_V2 = "bp0e_WdXqgNBIwlLukzyYA/MediaTimelineV2"
    const val GRAPH_TWEET = "b4pV7sWOe97RncwHcGESUA/ConversationTimeline"
    const val GRAPH_TWEET_RESULT = "nzme9KiYhfIOrrLrPP_XeQ/TweetResultByIdQuery"
    const val GRAPH_SEARCH = "bshMIjqDk8LTXTq4w91WKw/SearchTimeline"
    const val GRAPH_LIST_BY_ID = "cIUpT1UjuGgl_oWiY7Snhg/ListByRestId"
    const val GRAPH_LIST_BY_SLUG = "K6wihoTiTrzNzSF8y1aeKQ/ListBySlug"
    const val GRAPH_LIST_TWEETS = "VQf8_XQynI3WzH6xopOMMQ/ListTimeline"
    const val GRAPH_LIST_MEMBERS = "fuVHh5-gFn8zDBBxb8wOMA/ListMembers"

    const val USER_FIELD_TOGGLES = """{"withPayments":false,"withAuxiliaryUserLabels":true}"""
    const val USER_TWEETS_FIELD_TOGGLES = """{"withArticlePlainText":false}"""
    const val TWEET_DETAIL_FIELD_TOGGLES =
        """{"withArticleRichContentState":true,"withArticlePlainText":false,"withGrokAnalyze":false,"withDisallowedReplyControls":false}"""

    private val GQL_FEATURES_RAW = """
{
 "android_ad_formats_media_component_render_overlay_enabled": false,
 "android_graphql_skip_api_media_color_palette": false,
 "android_professional_link_spotlight_display_enabled": false,
 "articles_api_enabled": false,
 "articles_preview_enabled": true,
 "blue_business_profile_image_shape_enabled": false,
 "c9s_tweet_anatomy_moderator_badge_enabled": true,
 "commerce_android_shop_module_enabled": false,
 "communities_web_enable_tweet_community_results_fetch": true,
 "creator_subscriptions_quote_tweet_preview_enabled": false,
 "creator_subscriptions_subscription_count_enabled": false,
 "creator_subscriptions_tweet_preview_api_enabled": true,
 "freedom_of_speech_not_reach_fetch_enabled": true,
 "graphql_is_translatable_rweb_tweet_is_translatable_enabled": true,
 "grok_android_analyze_trend_fetch_enabled": false,
 "grok_translations_community_note_auto_translation_is_enabled": false,
 "grok_translations_community_note_translation_is_enabled": false,
 "grok_translations_post_auto_translation_is_enabled": false,
 "grok_translations_timeline_user_bio_auto_translation_is_enabled": false,
 "hidden_profile_likes_enabled": false,
 "highlights_tweets_tab_ui_enabled": false,
 "immersive_video_status_linkable_timestamps": false,
 "interactive_text_enabled": false,
 "longform_notetweets_consumption_enabled": true,
 "longform_notetweets_inline_media_enabled": true,
 "longform_notetweets_richtext_consumption_enabled": true,
 "longform_notetweets_rich_text_read_enabled": true,
 "mobile_app_spotlight_module_enabled": false,
 "payments_enabled": false,
 "post_ctas_fetch_enabled": true,
 "premium_content_api_read_enabled": false,
 "profile_label_improvements_pcf_label_in_post_enabled": true,
 "profile_label_improvements_pcf_label_in_profile_enabled": false,
 "responsive_web_edit_tweet_api_enabled": true,
 "responsive_web_enhance_cards_enabled": false,
 "responsive_web_graphql_exclude_directive_enabled": true,
 "responsive_web_graphql_skip_user_profile_image_extensions_enabled": false,
 "responsive_web_graphql_timeline_navigation_enabled": true,
 "responsive_web_grok_analysis_button_from_backend": true,
 "responsive_web_grok_analyze_button_fetch_trends_enabled": false,
 "responsive_web_grok_analyze_post_followups_enabled": true,
 "responsive_web_grok_annotations_enabled": true,
 "responsive_web_grok_community_note_auto_translation_is_enabled": false,
 "responsive_web_grok_image_annotation_enabled": true,
 "responsive_web_grok_imagine_annotation_enabled": true,
 "responsive_web_grok_share_attachment_enabled": true,
 "responsive_web_grok_show_grok_translated_post": false,
 "responsive_web_jetfuel_frame": true,
 "responsive_web_media_download_video_enabled": false,
 "responsive_web_profile_redirect_enabled": false,
 "responsive_web_text_conversations_enabled": false,
 "responsive_web_twitter_article_notes_tab_enabled": false,
 "responsive_web_twitter_article_tweet_consumption_enabled": true,
 "responsive_web_twitter_blue_verified_badge_is_enabled": true,
 "rweb_lists_timeline_redesign_enabled": true,
 "rweb_tipjar_consumption_enabled": true,
 "rweb_video_screen_enabled": false,
 "rweb_video_timestamps_enabled": false,
 "spaces_2022_h2_clipping": true,
 "spaces_2022_h2_spaces_communities": true,
 "standardized_nudges_misinfo": true,
 "subscriptions_feature_can_gift_premium": false,
 "subscriptions_verification_info_enabled": true,
 "subscriptions_verification_info_is_identity_verified_enabled": false,
 "subscriptions_verification_info_reason_enabled": true,
 "subscriptions_verification_info_verified_since_enabled": true,
 "super_follow_badge_privacy_enabled": false,
 "super_follow_exclusive_tweet_notifications_enabled": false,
 "super_follow_tweet_api_enabled": false,
 "super_follow_user_api_enabled": false,
 "tweet_awards_web_tipping_enabled": false,
 "tweet_with_visibility_results_prefer_gql_limited_actions_policy_enabled": true,
 "tweetypie_unmention_optimization_enabled": false,
 "unified_cards_ad_metadata_container_dynamic_card_content_query_enabled": false,
 "unified_cards_destination_url_params_enabled": false,
 "verified_phone_label_enabled": false,
 "vibe_api_enabled": false,
 "view_counts_everywhere_api_enabled": true,
 "hidden_profile_subscriptions_enabled": false
}
    """.trimIndent()

    val gqlFeaturesMinified: String by lazy { GQL_FEATURES_RAW.filter { !it.isWhitespace() } }

    fun restIdVars(restId: String, cursor: String?, count: Int): String =
        if (cursor.isNullOrEmpty()) {
            """{"rest_id":"$restId","count":$count}"""
        } else {
            """{"rest_id":"$restId","cursor":"${cursor.jsonEscape()}","count":$count}"""
        }

    fun userTweetsVars(userId: String, cursor: String?): String =
        if (cursor.isNullOrEmpty()) {
            """{"userId":"$userId","count":20,"includePromotedContent":false,"withQuickPromoteEligibilityTweetFields":true,"withVoice":true}"""
        } else {
            """{"userId":"$userId","cursor":"${cursor.jsonEscape()}","count":20,"includePromotedContent":false,"withQuickPromoteEligibilityTweetFields":true,"withVoice":true}"""
        }

    fun userTweetsAndRepliesVars(userId: String, cursor: String?): String =
        if (cursor.isNullOrEmpty()) {
            """{"userId":"$userId","count":20,"includePromotedContent":false,"withCommunity":true,"withVoice":true}"""
        } else {
            """{"userId":"$userId","cursor":"${cursor.jsonEscape()}","count":20,"includePromotedContent":false,"withCommunity":true,"withVoice":true}"""
        }

    fun userMediaVars(userId: String, cursor: String?, count: Int): String =
        if (cursor.isNullOrEmpty()) {
            """{"userId":"$userId","count":$count,"includePromotedContent":false,"withClientEventToken":false,"withBirdwatchNotes":false,"withVoice":true}"""
        } else {
            """{"userId":"$userId","cursor":"${cursor.jsonEscape()}","count":$count,"includePromotedContent":false,"withClientEventToken":false,"withBirdwatchNotes":false,"withVoice":true}"""
        }

    fun tweetVars(postId: String, cursor: String?): String =
        if (cursor.isNullOrEmpty()) {
            """{"postId":"$postId","includeHasBirdwatchNotes":false,"includePromotedContent":false,"withBirdwatchNotes":true,"withVoice":false,"withV2Timeline":true}"""
        } else {
            """{"postId":"$postId","cursor":"${cursor.jsonEscape()}","includeHasBirdwatchNotes":false,"includePromotedContent":false,"withBirdwatchNotes":true,"withVoice":false,"withV2Timeline":true}"""
        }

    private fun String.jsonEscape(): String = replace("\\", "\\\\").replace("\"", "\\\"")
}
