package dev.privater.nitterdroid.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GraphJsonParsersTest {

    @Test
    fun parseGraphUser_minimal() {
        val json = """
            {"data":{"user_result":{"result":{
              "rest_id":"99",
              "legacy":{
                "screen_name":"testuser",
                "name":"Test User",
                "description":"bio",
                "profile_image_url_https":"https://pbs.twimg.com/profile_normal.jpg",
                "followers_count":10,
                "friends_count":5,
                "statuses_count":123
              }
            }}}}
        """.trimIndent().replace("\n", "")
        val u = GraphJsonParsers.parseGraphUser(json)
        assertNotNull(u)
        assertEquals("testuser", u!!.username)
        assertEquals("Test User", u.fullName)
        assertEquals("99", u.id)
    }
}
