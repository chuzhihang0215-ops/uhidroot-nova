package com.uhidroot.app.domain.usecase

import com.uhidroot.app.domain.model.LogTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatLogUseCaseTest {
    private val format = FormatLogUseCase()

    @Test
    fun `i w e tags are coloured and stripped`() {
        val info = format("<i> 镜像：10 MB")
        assertEquals(LogTone.Progress, info.tone)
        assertTrue(info.text.startsWith("镜像："))

        val warning = format("<w> spray_len too small")
        assertEquals(LogTone.Warning, warning.tone)
        assertTrue(warning.text.startsWith("spray_len"))

        val error = format("<e> 无法读取所选文件")
        assertEquals(LogTone.Error, error.tone)
        assertTrue(error.text.startsWith("无法读取"))
    }

    @Test
    fun `result lines keep kotlin tone`() {
        val entry = format("<k> result: exploit failed (exit code=1)")
        assertEquals(LogTone.Error, entry.tone)
        assertTrue(entry.text.contains("result: exploit failed"))
    }
    @Test
    fun `result line tone reflects outcome`() {
        val f = FormatLogUseCase()
        assertEquals(LogTone.Success, f("result: exploit completed").tone)
        assertEquals(LogTone.Error, f("result: exploit failed (exit code=1)").tone)
        /* exit 4 必须带 <w> 前缀：裸文本会被 resultTone 判成 Success */
        assertEquals(LogTone.Warning, f("<w> result: exploit completed with warnings (exit code=4)").tone)
    }

}
