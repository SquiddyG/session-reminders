package com.squiddyg.sessionreminders;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;

public class MessageReminderPanelTest
{
	@Test
	public void loginNoteUsesLoginLabelsAndSendsTheCorrectAccount() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			AtomicReference<String> queued = new AtomicReference<>();
			AtomicReference<String> cleared = new AtomicReference<>();
			MessageReminderPanel panel = new MessageReminderPanel((p, m) -> queued.set(p + ":" + m), cleared::set, true);
			JTextArea editor = find(panel, JTextArea.class).get(0);
			JButton queue = find(panel, JButton.class).stream().filter(b -> b.getText().equals("Remind me next login")).findFirst().get();
			JButton clear = find(panel, JButton.class).stream().filter(b -> b.getText().equals("Cancel note")).findFirst().get();
			assertFalse(queue.isEnabled());
			panel.showState("A", "", false);
			editor.setText("Gear at Zulrah");
			queue.doClick();
			assertEquals("A:Gear at Zulrah", queued.get());
			panel.showState("A", "Gear at Zulrah", true);
			assertEquals("Update for next login", queue.getText());
			assertEquals("Done", clear.getText());
			clear.doClick();
			assertEquals("A", cleared.get());
			panel.showState("B", "", false);
			assertEquals("", editor.getText());
			assertFalse(clear.isEnabled());
		});
	}

	@Test
	public void controlsValidateTextAndSendTheDisplayedAccount() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			AtomicReference<String> queued = new AtomicReference<>();
			AtomicReference<String> cleared = new AtomicReference<>();
			MessageReminderPanel panel = new MessageReminderPanel(
				(profile, message) -> queued.set(profile + ":" + message), cleared::set);
			JTextArea editor = find(panel, JTextArea.class).get(0);
			List<JButton> buttons = find(panel, JButton.class);
			JButton queue = buttons.stream().filter(b -> b.getText().equals("Remind me next bank")).findFirst().get();
			JButton clear = buttons.stream().filter(b -> b.getText().equals("Cancel reminder")).findFirst().get();
			assertFalse(editor.isEnabled());
			assertFalse(queue.isEnabled());
			panel.showState("account-A", "", false);
			editor.setText("Restock tablets");
			assertTrue(queue.isEnabled());
			queue.doClick();
			assertEquals("account-A:Restock tablets", queued.get());
			editor.setText("x".repeat(241));
			assertFalse(queue.isEnabled());
			panel.showState("account-A", "Restock tablets", true);
			assertEquals("Done", clear.getText());
			clear.doClick();
			assertEquals("account-A", cleared.get());
			panel.showState("account-B", "", false);
			assertEquals("", editor.getText());
			assertFalse(clear.isEnabled());
		});
	}

	@Test
	public void incomingReminderDoesNotOverwriteAnUnsavedEdit() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			MessageReminderPanel panel = new MessageReminderPanel((p, m) -> {}, p -> {});
			panel.showState("account-A", "Original", false);
			JTextArea editor = find(panel, JTextArea.class).get(0);
			editor.setText("Edited draft");
			panel.showState("account-A", "Original", true);
			assertEquals("Edited draft", editor.getText());
		});
	}

	private static <T> List<T> find(Container parent, Class<T> type)
	{
		List<T> found = new ArrayList<>();
		for (Component child : parent.getComponents())
		{
			if (type.isInstance(child))
			{
				found.add(type.cast(child));
			}
			if (child instanceof Container)
			{
				found.addAll(find((Container) child, type));
			}
		}
		return found;
	}
}
