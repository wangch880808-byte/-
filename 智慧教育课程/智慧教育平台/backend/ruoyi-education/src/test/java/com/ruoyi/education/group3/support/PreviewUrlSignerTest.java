package com.ruoyi.education.group3.support;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PreviewUrlSignerTest
{
    private static final long RELEASE_ID = 61L;
    private static final long VERSION_ID = 71L;
    private static final long BINDING_ID = 81L;
    private static final long SESSION_ID = 91L;
    private static final int PAGE_NO = 2;

    private final PreviewUrlSigner signer = new PreviewUrlSigner("test-secret", "", 120);

    @Test
    void signAndVerifyWithSameParameters()
    {
        long exp = Instant.now().getEpochSecond() + 120;
        String sig = signer.sign(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO, exp);
        assertTrue(signer.verify(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO, exp, sig));
    }

    @Test
    void rejectTamperedParameter()
    {
        long exp = Instant.now().getEpochSecond() + 120;
        String sig = signer.sign(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO, exp);
        assertFalse(signer.verify(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO + 1, exp, sig));
        assertFalse(signer.verify(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO, exp,
                (sig.startsWith("0") ? "1" : "0") + sig.substring(1)));
        assertFalse(signer.verify(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID + 1, PAGE_NO, exp, sig));
    }

    @Test
    void rejectExpiredOrMissingSignature()
    {
        long exp = Instant.now().getEpochSecond() - 1;
        String sig = signer.sign(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO, exp);
        assertFalse(signer.verify(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO, exp, sig));
        assertFalse(signer.verify(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO,
                Instant.now().getEpochSecond() + 120, null));
    }

    @Test
    void rejectSignatureFromAnotherSecret()
    {
        long exp = Instant.now().getEpochSecond() + 120;
        String sig = new PreviewUrlSigner("another-secret", "", 120)
                .sign(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO, exp);
        assertFalse(signer.verify(RELEASE_ID, VERSION_ID, BINDING_ID, SESSION_ID, PAGE_NO, exp, sig));
    }
}
