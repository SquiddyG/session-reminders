package com.squiddyg.sessionreminders;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class SessionRemindersOverlayTest
{
	@Test
	public void wrapsWordsAndLongTokensWithoutParsingUserText()
	{
		Graphics2D graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		try
		{
			graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
			FontMetrics metrics = graphics.getFontMetrics();
			List<String> words = SessionRemindersOverlay.wrap("Bring more teleport tablets", metrics, metrics.stringWidth("Bring more"));
			assertEquals("Bring more", words.get(0));
			String literal = "<col=ff0000>" + "x".repeat(80);
			List<String> tokens = SessionRemindersOverlay.wrap(literal, metrics, 220);
			assertEquals(literal, String.join("", tokens));
			for (String line : tokens)
			{
				assertTrue(metrics.stringWidth(line) <= 220);
			}
		}
		finally
		{
			graphics.dispose();
		}
	}
}
