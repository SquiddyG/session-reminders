package com.squiddyg.sessionreminders;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;

public class RecapPanelTest
{
	@Test
	public void showsOnlyTheSelectedAccountsRecapAndTogglesIt() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			AtomicReference<String> toggled = new AtomicReference<>();
			RecapPanel panel = new RecapPanel(toggled::set);
			JButton toggle = (JButton) Arrays.stream(panel.getComponents()).filter(c -> c instanceof JButton).findFirst().get();
			JTextArea text = (JTextArea) Arrays.stream(panel.getComponents()).filter(c -> c instanceof JTextArea).findFirst().get();
			assertFalse(toggle.isEnabled());
			panel.showState("A", "Last session\n100 XP gained", true);
			assertTrue(toggle.isEnabled());
			assertEquals("Dismiss recap", toggle.getText());
			toggle.doClick();
			assertEquals("A", toggled.get());
			panel.showState("A", "Last session\n100 XP gained", false);
			assertEquals("Show recap", toggle.getText());
			panel.showState("B", null, false);
			assertFalse(toggle.isEnabled());
			assertFalse(text.getText().contains("100 XP"));
			panel.showState(null, null, false);
			assertTrue(text.getText().contains("Log in"));
		});
	}
}
