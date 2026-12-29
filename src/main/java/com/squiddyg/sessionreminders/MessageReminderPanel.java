package com.squiddyg.sessionreminders;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;

final class MessageReminderPanel extends PluginPanel
{
	private final JTextArea editor = new JTextArea(5, 16);
	private final JLabel status = new JLabel("Log in to set a reminder.");
	private final JLabel counter = new JLabel("0 / 240");
	private final JButton queue = new JButton("Remind me next bank");
	private final JButton clear = new JButton("Cancel reminder");
	private String profile;
	private String savedMessage = "";
	private boolean pending;
	private final boolean loginNote;

	MessageReminderPanel(BiConsumer<String, String> onQueue, Consumer<String> onClear)
	{
		this(onQueue, onClear, false);
	}

	MessageReminderPanel(BiConsumer<String, String> onQueue, Consumer<String> onClear, boolean loginNote)
	{
		this.loginNote = loginNote;
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(12, 8, 12, 8));
		JPanel body = new JPanel();
		body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
		body.setBackground(ColorScheme.DARK_GRAY_COLOR);
		JLabel title = new JLabel(loginNote ? "Next login note" : "Bank reminder");
		title.setForeground(ColorScheme.BRAND_ORANGE);
		body.add(title);
		body.add(Box.createVerticalStrut(12));
		body.add(status);
		body.add(Box.createVerticalStrut(10));
		editor.setLineWrap(true);
		editor.setWrapStyleWord(true);
		editor.setToolTipText(loginNote ? "What would you like to remember when you next log in?"
			: "What would you like to remember at your next bank visit?");
		JScrollPane scroll = new JScrollPane(editor);
		scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
		body.add(scroll);
		body.add(counter);
		body.add(Box.createVerticalStrut(8));
		body.add(queue);
		body.add(Box.createVerticalStrut(8));
		body.add(clear);
		add(body, BorderLayout.NORTH);

		editor.getDocument().addDocumentListener(new DocumentListener()
		{
			public void insertUpdate(DocumentEvent e) { updateControls(); }
			public void removeUpdate(DocumentEvent e) { updateControls(); }
			public void changedUpdate(DocumentEvent e) { updateControls(); }
		});
		queue.addActionListener(e -> onQueue.accept(profile, editor.getText()));
		clear.addActionListener(e -> onClear.accept(profile));
		showState(null, "", false);
	}

	void showState(String profile, String message, boolean due)
	{
		boolean replaceEditor = !java.util.Objects.equals(this.profile, profile) || !savedMessage.equals(message);
		this.profile = profile;
		savedMessage = message;
		pending = !message.isEmpty();
		if (replaceEditor)
		{
			editor.setText(message);
		}
		editor.setEnabled(profile != null);
		status.setText(profile == null ? "Log in to set a reminder."
			: due ? loginNote ? "Your login note is here." : "Your bank reminder is here."
			: pending ? loginNote ? "Queued for your next login." : "Queued for your next bank visit."
			: loginNote ? "Leave a note for next time." : "What do you need at the bank?");
		clear.setText(due ? "Done" : loginNote ? "Cancel note" : "Cancel reminder");
		updateControls();
	}

	private void updateControls()
	{
		int length = editor.getText().trim().length();
		boolean valid = length > 0 && length <= ReminderState.MAX_LENGTH;
		counter.setText(length + " / " + ReminderState.MAX_LENGTH);
		counter.setForeground(length > ReminderState.MAX_LENGTH ? ColorScheme.PROGRESS_ERROR_COLOR : Color.LIGHT_GRAY);
		queue.setEnabled(profile != null && valid);
		queue.setText(loginNote ? pending ? "Update for next login" : "Remind me next login"
			: pending ? "Update for next bank" : "Remind me next bank");
		clear.setEnabled(profile != null && pending);
	}
}
