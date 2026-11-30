package sjorsverhoef.bigbicep.lsp

import junit.framework.TestCase

class DotnetRuntimesTest : TestCase() {

    fun testParsesListRuntimesOutput() {
        val output = """
            Microsoft.AspNetCore.App 8.0.11 [/usr/share/dotnet/shared/Microsoft.AspNetCore.App]
            Microsoft.NETCore.App 8.0.11 [/usr/share/dotnet/shared/Microsoft.NETCore.App]
            Microsoft.NETCore.App 10.0.7 [C:\Program Files\dotnet\shared\Microsoft.NETCore.App]
            Microsoft.NETCore.App 11.0.0-preview.1.25080.5 [/x/shared/Microsoft.NETCore.App]
            garbage line
        """.trimIndent()

        val runtimes = DotnetRuntimes.parseListRuntimes(output)

        assertEquals(4, runtimes.size)
        assertEquals(DotnetRuntime("Microsoft.NETCore.App", "10.0.7", "C:\\Program Files\\dotnet\\shared\\Microsoft.NETCore.App"), runtimes[2])
        assertEquals(listOf(8, 8, 10, 11), runtimes.map { it.majorVersion })
    }

    fun testRequiredMajorVersionFromRuntimeConfig() {
        val single = """{"runtimeOptions":{"tfm":"net10.0","framework":{"name":"Microsoft.NETCore.App","version":"10.0.0"}}}"""
        val multiple = """{"runtimeOptions":{"frameworks":[{"name":"Microsoft.AspNetCore.App","version":"9.0.0"},{"name":"Microsoft.NETCore.App","version":"9.0.0"}]}}"""

        assertEquals(10, DotnetRuntimes.parseRequiredMajorVersion(single))
        assertEquals(9, DotnetRuntimes.parseRequiredMajorVersion(multiple))
        assertNull(DotnetRuntimes.parseRequiredMajorVersion("""{"runtimeOptions":{}}"""))
    }
}
