package com.squiddyg.sessionreminders;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;

final class SessionRemindersOverlay extends Overlay
{
	private final SessionRemindersPlugin plugin;

	SessionRemindersOverlay(SessionRemindersPlugin plugin)
	{
		this.plugin = plugin;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		String message = plugin.getDueMessage();
		if (message == null)
		{
			return null;
		}
		FontMetrics metrics = graphics.getFontMetrics();
		List<String> lines = wrap(message, metrics, 220);
		int lineHeight = metrics.getHeight();
		int height = (lines.size() + 2) * lineHeight + 24;
		graphics.setColor(new Color(30, 30, 30, 235));
		graphics.fillRoundRect(0, 0, 240, height, 8, 8);
		graphics.setColor(ColorScheme.BRAND_ORANGE);
		int y = 10 + metrics.getAscent();
		graphics.drawString("Session Reminders", 10, y);
		graphics.setColor(Color.WHITE);
		for (String line : lines)
		{
			y += lineHeight;
			graphics.drawString(line, 10, y);
		}
		graphics.setColor(Color.LIGHT_GRAY);
		graphics.drawString("Manage reminders in the sidebar.", 10, y + lineHeight + 6);
		return new Dimension(240, height);
	}

	// Draw literal text, including angle brackets, without RuneLite markup parsing.
	static List<String> wrap(String text, FontMetrics metrics, int width)
	{
		List<String> lines = new ArrayList<>();
		for (String paragraph : text.split("\\R", -1))
		{
			String remaining = paragraph;
			while (metrics.stringWidth(remaining) > width)
			{
				int fit = 0;
				for (int offset = 0; offset < remaining.length();)
				{
					int next = offset + Character.charCount(remaining.codePointAt(offset));
					if (fit > 0 && metrics.stringWidth(remaining.substring(0, next)) > width)
					{
						break;
					}
					fit = next;
					offset = next;
				}
				int space = remaining.lastIndexOf(' ', fit);
				int end = space > 0 ? space : fit;
				lines.add(remaining.substring(0, end));
				remaining = remaining.substring(space > 0 ? end + 1 : end);
			}
			lines.add(remaining);
		}
		return lines;
	}
}
