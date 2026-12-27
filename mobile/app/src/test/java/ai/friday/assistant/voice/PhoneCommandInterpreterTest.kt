package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class PhoneCommandInterpreterTest {
    @Test fun `recognizes global navigation commands`() {
        assertEquals(PhoneControlCommand.Back, PhoneCommandInterpreter.parse("go back"))
        assertEquals(PhoneControlCommand.Home, PhoneCommandInterpreter.parse("go home"))
        assertEquals(PhoneControlCommand.Notifications, PhoneCommandInterpreter.parse("show notifications"))
        assertEquals(PhoneControlCommand.QuickSettings, PhoneCommandInterpreter.parse("open quick settings"))
    }

    @Test fun `recognizes app and semantic screen actions`() {
        assertEquals(PhoneControlCommand.OpenApp("WhatsApp"), PhoneCommandInterpreter.parse("open WhatsApp"))
        assertEquals(PhoneControlCommand.TapText("Settings"), PhoneCommandInterpreter.parse("tap Settings"))
        assertEquals(PhoneControlCommand.TypeText("hello world"), PhoneCommandInterpreter.parse("type hello world"))
        assertEquals(PhoneControlCommand.ScrollForward, PhoneCommandInterpreter.parse("scroll down"))
    }

    @Test fun `recognizes common device-control voice commands`() {
        assertEquals(PhoneControlCommand.OpenSettings, PhoneCommandInterpreter.parse("open settings"))
        assertEquals(PhoneControlCommand.PlayMedia, PhoneCommandInterpreter.parse("play music"))
        assertEquals(PhoneControlCommand.PauseMedia, PhoneCommandInterpreter.parse("pause music"))
        assertEquals(PhoneControlCommand.NextTrack, PhoneCommandInterpreter.parse("next track"))
        assertEquals(PhoneControlCommand.PreviousTrack, PhoneCommandInterpreter.parse("previous song"))
        assertEquals(PhoneControlCommand.VolumeUp, PhoneCommandInterpreter.parse("increase volume"))
        assertEquals(PhoneControlCommand.VolumeDown, PhoneCommandInterpreter.parse("quieter"))
        assertEquals(PhoneControlCommand.SetMediaVolume(30), PhoneCommandInterpreter.parse("set media volume to 30 percent"))
        assertEquals(PhoneControlCommand.SetMediaVolume(30), PhoneCommandInterpreter.parse("set the volume to 30%"))
        assertEquals(PhoneControlCommand.SetBrightness(45), PhoneCommandInterpreter.parse("set brightness to 45%"))
        assertEquals(PhoneControlCommand.SetBrightness(45), PhoneCommandInterpreter.parse("set brightness to 45 percent"))
        assertNull(PhoneCommandInterpreter.parse("set brightness to 0 percent"))
        assertNull(PhoneCommandInterpreter.parse("set media volume to 101 percent"))
        assertEquals(PhoneControlCommand.Back, PhoneCommandInterpreter.parse("ارجع للخلف"))
        assertEquals(PhoneControlCommand.OpenSettings, PhoneCommandInterpreter.parse("افتح الإعدادات"))
        assertEquals(PhoneControlCommand.OpenApp("واتساب"), PhoneCommandInterpreter.parse("افتح واتساب"))
        assertEquals(PhoneControlCommand.OpenApp("واتساب"), PhoneCommandInterpreter.parse("يا فرايداي افتح واتساب"))
        assertEquals(PhoneControlCommand.Back, PhoneCommandInterpreter.parse("فرايداي ارجع للخلف"))
        assertEquals(PhoneControlCommand.VolumeUp, PhoneCommandInterpreter.parse("علي الصوت"))
        assertEquals(PhoneControlCommand.VolumeDown, PhoneCommandInterpreter.parse("وطي الصوت"))
        assertEquals(PhoneControlCommand.SetMediaVolume(35), PhoneCommandInterpreter.parse("خلي صوت الميديا 35%"))
        assertEquals(PhoneControlCommand.SetBrightness(40), PhoneCommandInterpreter.parse("خلي السطوع 40%"))
        assertEquals(PhoneControlCommand.OpenInternetPanel, PhoneCommandInterpreter.parse("open wifi settings"))
        assertEquals(PhoneControlCommand.OpenInternetPanel, PhoneCommandInterpreter.parse("turn off wifi"))
    }

    @Test fun `sensitive screen interactions are explicitly confirmation gated`() {
        assertTrue(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneCommandInterpreter.parse("tap Delete")!!
        ))
        assertTrue(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneCommandInterpreter.parse("type my password 1234")!!
        ))
        assertFalse(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneCommandInterpreter.parse("type hello")!!
        ))
        assertFalse(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneCommandInterpreter.parse("tap Settings")!!
        ))
        assertFalse(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneCommandInterpreter.parse("go home")!!
        ))
        assertEquals("high", PhoneCommandInterpreter.risk(PhoneCommandInterpreter.parse("tap Send")!!))
        assertEquals("medium", PhoneCommandInterpreter.risk(PhoneCommandInterpreter.parse("tap Settings")!!))
    }

    @Test fun `recognizes natural polite voice phrasing`() {
        assertEquals(PhoneControlCommand.Back, PhoneCommandInterpreter.parse("Hey Friday, could you take me back please?"))
        assertEquals(PhoneControlCommand.Home, PhoneCommandInterpreter.parse("Friday, please take me home."))
        assertEquals(PhoneControlCommand.OpenApp("Spotify"), PhoneCommandInterpreter.parse("Can you open Spotify please?"))
        assertEquals(PhoneControlCommand.TapText("Send"), PhoneCommandInterpreter.parse("Hey Friday, tap Send please"))
        assertEquals(PhoneControlCommand.TypeText("hello there"), PhoneCommandInterpreter.parse("Could you type hello there please?"))
    }

    @Test fun `compound app requests are deferred to the contextual Friday planner`() {
        val request = "open WhatsApp and send a message"
        assertNull(PhoneCommandInterpreter.parse(request))
        assertTrue(PhoneActionPlanner.isLikelyDeviceRequest(request))
    }

    @Test fun `recognizes bounded tablet voice commands in English and Arabic`() {
        assertEquals(PhoneControlCommand.TabletStatus, PhoneCommandInterpreter.parse("tablet status"))
        assertEquals(PhoneControlCommand.TabletOpenApp("com.whatsapp"),
            PhoneCommandInterpreter.parse("tablet open package com.whatsapp"))
        assertEquals(PhoneControlCommand.TabletTapText("Continue"),
            PhoneCommandInterpreter.parse("tablet tap Continue"))
        assertEquals(PhoneControlCommand.TabletTypeText("Send this Now"),
            PhoneCommandInterpreter.parse("tablet type Send this Now"))
        assertEquals(PhoneControlCommand.TabletTypeText("hello world"),
            PhoneCommandInterpreter.parse("tablet type hello world"))
        assertEquals(PhoneControlCommand.TabletScroll("down"),
            PhoneCommandInterpreter.parse("tablet scroll down"))
        assertEquals(PhoneControlCommand.TabletSwipe("left"),
            PhoneCommandInterpreter.parse("tablet swipe left"))
        assertEquals(PhoneControlCommand.TabletBack, PhoneCommandInterpreter.parse("tablet back"))
        assertEquals(PhoneControlCommand.TabletCancel, PhoneCommandInterpreter.parse("tablet cancel"))
        assertEquals(PhoneControlCommand.TabletCancel, PhoneCommandInterpreter.parse("الغاء التابلت"))
        assertEquals(PhoneControlCommand.TabletStatus, PhoneCommandInterpreter.parse("حالة التابلت"))
        assertEquals(PhoneControlCommand.TabletTapText("استمرار"),
            PhoneCommandInterpreter.parse("اضغط على التابلت استمرار"))
        assertEquals(PhoneControlCommand.TabletTypeText("مرحبا"),
            PhoneCommandInterpreter.parse("اكتب على التابلت مرحبا"))
        assertEquals(PhoneControlCommand.TabletScroll("down"),
            PhoneCommandInterpreter.parse("اسكرول التابلت لتحت"))
        assertEquals(PhoneControlCommand.TabletBack, PhoneCommandInterpreter.parse("ارجع في التابلت"))
    }

    @Test fun `ambiguous tablet requests are not confused with ordinary phone commands`() {
        assertTrue(PhoneCommandInterpreter.isTabletCommandIntent("open WhatsApp on the tablet"))
        assertTrue(PhoneCommandInterpreter.isTabletCommandIntent("افتح واتساب على التابلت"))
        assertFalse(PhoneCommandInterpreter.isTabletCommandIntent("open WhatsApp"))
        assertTrue(PhoneCommandInterpreter.isTabletCommandIntent("open WhatsApp on tab"))
        assertNull(PhoneCommandInterpreter.parse("open WhatsApp on the tablet"))
        assertNull(PhoneCommandInterpreter.parse("open WhatsApp on tab"))
    }

    @Test fun `tablet typing and consequential taps remain confirmation gated`() {
        assertTrue(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneCommandInterpreter.parse("tablet type send this message")!!
        ))
        assertTrue(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneCommandInterpreter.parse("tablet tap Delete")!!
        ))
        assertFalse(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneCommandInterpreter.parse("tablet status")!!
        ))
        assertFalse(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneCommandInterpreter.parse("tablet open package com.whatsapp")!!
        ))
    }

    @Test fun `does not guess complex or ambiguous commands`() {
        assertNull(PhoneCommandInterpreter.parse("send the message to my friend"))
        assertNull(PhoneCommandInterpreter.parse("do something"))
        assertNull(PhoneCommandInterpreter.parse(""))
    }
}
