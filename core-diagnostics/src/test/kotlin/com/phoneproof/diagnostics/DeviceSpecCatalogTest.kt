package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.catalog.DeviceSpecCatalog
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class DeviceSpecCatalogTest {

    // Unit tests run with the module folder as the working directory.
    private val specs = DeviceSpecCatalog.parse(
        File("src/main/assets/${DeviceSpecCatalog.ASSET_NAME}").readText(),
    )

    @Test
    fun `the bundled catalogue parses to 47 models`() {
        assertEquals(47, specs.size)
    }

    @Test
    fun `no model is listed twice`() {
        assertEquals(specs.size, specs.map { it.model.lowercase() }.distinct().size)
    }

    @Test
    fun `only one row is marked verified`() {
        assertEquals(1, specs.count { it.verified })
    }
}
