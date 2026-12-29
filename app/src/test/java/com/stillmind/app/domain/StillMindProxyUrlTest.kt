package com.stillmind.app.domain

import com.stillmind.app.data.remote.StillMindProxyClient
import org.junit.Assert.assertEquals
import org.junit.Test

class StillMindProxyUrlTest {
    @Test
    fun join_trimsSlashAndAppendsPath() {
        assertEquals(
            "https://stillmind.example.com/v1/chat",
            StillMindProxyClient.join("https://stillmind.example.com/", "/v1/chat"),
        )
        assertEquals(
            "https://stillmind.example.com/health",
            StillMindProxyClient.join(" https://stillmind.example.com ", "/health"),
        )
    }
}
