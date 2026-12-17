package com.shizhang.ledger

import com.shizhang.ledger.domain.FORTUNES
import com.shizhang.ledger.domain.LICENSE_PUBLIC_KEY_B64
import com.shizhang.ledger.domain.License
import com.shizhang.ledger.domain.LICENSE_PREFIX_FOR_TEST
import com.shizhang.ledger.domain.TEST_PUBLIC_KEY_B64
import com.shizhang.ledger.domain.TEST_VECTOR_TAMPERED_PAYLOAD
import com.shizhang.ledger.domain.TEST_VECTOR_TAMPERED_SIG
import com.shizhang.ledger.domain.TEST_VECTOR_TAMPERED_SIG_MID
import com.shizhang.ledger.domain.TEST_VECTOR_VALID
import com.shizhang.ledger.domain.TEST_VECTOR_WRONG_PRODUCT
import com.shizhang.ledger.domain.TEST_VECTOR_WRONG_VERSION
import com.shizhang.ledger.domain.TEST_VECTOR_OLD_ISSUED_AT
import com.shizhang.ledger.domain.base64Url
import com.shizhang.ledger.domain.base64UrlDecode
import com.shizhang.ledger.domain.fortuneAt
import com.shizhang.ledger.domain.fortuneNo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LicenseTest {

    @Test fun validCodeVerifiesWithTestKey() {
        val p = License.verify(TEST_VECTOR_VALID, TEST_PUBLIC_KEY_B64)
        assertNotNull(p)
        assertEquals(1, p.v)
        assertEquals("shizhang_pro", p.product)
        assertEquals("desktop", p.edition)
        assertEquals(1767225600000L, p.issuedAt)
        assertEquals("SZ-TEST-0001", p.licenseId)
    }

    @Test fun validCodeWithSurroundingWhitespaceStillVerifies() {
        val p = License.verify("  \n" + TEST_VECTOR_VALID + "\n", TEST_PUBLIC_KEY_B64)
        assertNotNull(p)
    }

    @Test fun validCodeIsRejectedByProductionKey() {
        assertNull(License.verify(TEST_VECTOR_VALID))
        assertNull(License.verify(TEST_VECTOR_VALID, LICENSE_PUBLIC_KEY_B64))
    }

    @Test fun wrongProductIsRejected() {
        assertNull(License.verify(TEST_VECTOR_WRONG_PRODUCT, TEST_PUBLIC_KEY_B64))
    }

    @Test fun wrongVersionIsRejected() {
        assertNull(License.verify(TEST_VECTOR_WRONG_VERSION, TEST_PUBLIC_KEY_B64))
    }

    @Test fun tamperedPayloadIsRejected() {
        assertNull(License.verify(TEST_VECTOR_TAMPERED_PAYLOAD, TEST_PUBLIC_KEY_B64))
    }

    @Test fun tamperedSignatureLastCharIsRejected() {
        assertNull(License.verify(TEST_VECTOR_TAMPERED_SIG, TEST_PUBLIC_KEY_B64))
    }

    @Test fun tamperedSignatureMiddleIsRejected() {
        assertNull(License.verify(TEST_VECTOR_TAMPERED_SIG_MID, TEST_PUBLIC_KEY_B64))
    }

    @Test fun oldIssuedAtIsStillValidPerpetualLicense() {
        // 一次买断，无到期时间：旧 issuedAt 的合法签名仍然有效
        val p = License.verify(TEST_VECTOR_OLD_ISSUED_AT, TEST_PUBLIC_KEY_B64)
        assertNotNull(p)
        assertEquals("SZ-TEST-OLD", p.licenseId)
    }

    @Test fun emptyAndBlankCodesRejected() {
        assertNull(License.verify("", TEST_PUBLIC_KEY_B64))
        assertNull(License.verify("   ", TEST_PUBLIC_KEY_B64))
        assertNull(License.verify(null, TEST_PUBLIC_KEY_B64))
    }

    @Test fun malformedCodeRejected() {
        assertNull(License.verify("SZ1-", TEST_PUBLIC_KEY_B64))
        assertNull(License.verify("SZ1-abc", TEST_PUBLIC_KEY_B64))
        assertNull(License.verify("SZ1-abc.def", TEST_PUBLIC_KEY_B64))
        assertNull(License.verify("SZ1-!!!.???", TEST_PUBLIC_KEY_B64))
        assertNull(License.verify("SZ2-" + TEST_VECTOR_VALID.removePrefix("SZ1-"), TEST_PUBLIC_KEY_B64))
    }

    @Test fun parsePayloadRejectsMissingFields() {
        assertNull(License.parsePayload("v=1&product=shizhang_pro"))
        assertNull(License.parsePayload("v=x&product=shizhang_pro&edition=desktop&issuedAt=1&licenseId=a"))
        assertNull(License.parsePayload("v=1&product=shizhang_pro&edition=desktop&issuedAt=abc&licenseId=a"))
        assertNull(License.parsePayload("v=1&product=shizhang_pro&edition=desktop&issuedAt=1&licenseId="))
        assertNull(License.parsePayload("v1product"))
    }

    @Test fun payloadStringExactFormat() {
        assertEquals(
            "v=1&product=shizhang_pro&edition=desktop&issuedAt=1767225600000&licenseId=SZ-TEST-0001",
            License.payloadString(1767225600000L, "SZ-TEST-0001"),
        )
    }

    @Test fun base64UrlRoundTripAndInvalid() {
        val bytes = byteArrayOf(0, 1, 2, -1, -128, 127, 65)
        val s = base64Url(bytes)
        assertTrue(s.none { it == '+' || it == '/' || it == '=' })
        assertEquals(bytes.toList(), base64UrlDecode(s)?.toList())
        assertNull(base64UrlDecode("!!!!")) // 非法字符 → null
    }

    @Test fun prefixConstantIsSz1() {
        assertTrue(TEST_VECTOR_VALID.startsWith(LICENSE_PREFIX_FOR_TEST))
        assertEquals("SZ1-", LICENSE_PREFIX_FOR_TEST)
    }

    @Test fun fortunesListIsExactSix() {
        assertEquals(6, FORTUNES.size)
        assertEquals("把最难的先做掉", FORTUNES[0].yi)
        assertEquals("睡前再来一把", FORTUNES[0].ji)
        assertEquals("出门晒十分钟太阳", FORTUNES[1].yi)
        assertEquals("在桌前刷半天手机", FORTUNES[1].ji)
        assertEquals("给明天留一件小事", FORTUNES[2].yi)
        assertEquals("把日程排得满满当当", FORTUNES[2].ji)
        assertEquals("早一点关灯", FORTUNES[3].yi)
        assertEquals("拿熬夜当赚到", FORTUNES[3].ji)
        assertEquals("约朋友吃顿饭", FORTUNES[4].yi)
        assertEquals("一个人硬扛", FORTUNES[4].ji)
        assertEquals("把旧账翻篇", FORTUNES[5].yi)
        assertEquals("为昨天补太多分", FORTUNES[5].ji)
    }

    @Test fun fortuneAtWrapsAndHandlesNegative() {
        assertEquals(FORTUNES[0], fortuneAt(6))
        assertEquals(FORTUNES[5], fortuneAt(-1))
        assertEquals(FORTUNES[1], fortuneAt(7))
    }

    @Test fun fortuneNoIsPaddedAndWraps() {
        assertEquals("01", fortuneNo(0))
        assertEquals("06", fortuneNo(5))
        assertEquals("01", fortuneNo(6))
        assertEquals("06", fortuneNo(-1))
    }
}