package com.steve.ai.action;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActionResultTest {

    @Test
    void successFactoriesNeverRequestReplanning() {
        ActionResult result = ActionResult.success("done");
        assertTrue(result.isSuccess());
        assertEquals("done", result.getMessage());
        assertFalse(result.requiresReplanning());
    }

    @Test
    void failureFactoriesRequestReplanningByDefault() {
        ActionResult result = ActionResult.failure("blocked");
        assertFalse(result.isSuccess());
        assertEquals("blocked", result.getMessage());
        assertTrue(result.requiresReplanning());

        ActionResult finalFailure = ActionResult.failure("unsupported", false);
        assertFalse(finalFailure.isSuccess());
        assertFalse(finalFailure.requiresReplanning());
    }

    @Test
    void twoArgumentConstructorInfersReplanningFromFailure() {
        assertFalse(new ActionResult(true, "ok").requiresReplanning());
        assertTrue(new ActionResult(false, "bad").requiresReplanning());
    }

    @Test
    void successCannotRequireReplanning() {
        ActionResult result = new ActionResult(true, "ok", true);
        assertTrue(result.isSuccess());
        assertFalse(result.requiresReplanning());
    }

    @Test
    void nullMessageBecomesEmptyString() {
        ActionResult success = new ActionResult(true, null);
        assertEquals("", success.getMessage());
        ActionResult failure = new ActionResult(false, null, true);
        assertEquals("", failure.getMessage());
        assertTrue(failure.requiresReplanning());
    }

    @Test
    void toStringIncludesAllFields() {
        String text = new ActionResult(false, "timeout", true).toString();
        assertTrue(text.contains("success=false"));
        assertTrue(text.contains("message='timeout'"));
        assertTrue(text.contains("requiresReplanning=true"));
    }
}
