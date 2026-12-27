package freewill.github

import com.sun.net.httpserver.HttpServer
import freewill.contracts.Problem
import java.io.File
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class GitHubTest {
    private val asked = mutableListOf<String>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { call ->
            asked += call.requestURI.path
            val next = mapOf("/moved" to "/file", "/away" to "http://localhost:${address.port}/file", "/round" to "/round")[call.requestURI.path]
            if (next != null) call.responseHeaders.add("Location", next)
            call.sendResponseHeaders(if (next != null) 302 else if (call.requestURI.path == "/file") 200 else 404, 4)
            call.responseBody.use { it.write("file".toByteArray()) }
        }
        start()
    }
    private val to = File.createTempFile("update", null).apply { delete() }

    @After fun stop() { server.stop(0); to.delete() }

    private fun fetch(path: String) = runBlocking { GitHub { it.host == "127.0.0.1" }.fetch("http://127.0.0.1:${server.address.port}$path", to) }

    @Test fun `brings a file, also when it was moved`() {
        fetch("/moved")
        assertEquals("file", to.readText())
    }

    @Test fun `never follows to another address`() {
        assertThrows(Problem::class.java) { fetch("/away") }
        assertEquals(listOf("/away"), asked)
        assertFalse(to.exists())
    }

    @Test fun `gives up on circles and missing files`() = listOf("/round", "/none").forEach { assertThrows(Problem::class.java) { fetch(it) } }

    @Test fun `opens nothing but GitHub, and only encrypted`() = listOf("http://github.com/x", "https://github.com.evil.example/x", "https://evil.example/x").forEach { link ->
        assertThrows(link, Problem::class.java) { runBlocking { GitHub().fetch(link, to) } }
    }
}
