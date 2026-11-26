package client;

import javax.swing.JButton;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * 담당: 하늘
 * 하는 일: 배경색을 직접 칠하는 버튼.
 * macOS 기본 모양(Aqua)은 JButton 의 setBackground 를 무시해서, 어두운 글자색을 쓰면 버튼이 안 보인다.
 * (CCTV 끄기 버튼이 맥에서 보이지 않던 문제) 그래서 배경과 글자를 직접 그린다.
 */
public class FlatButton extends JButton {
    public FlatButton(String text) {
        super(text);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color bg = getBackground();
        if (getModel().isPressed()) bg = bg.darker();
        g.setColor(bg);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
        g.setColor(getForeground());
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        String t = getText();
        g.drawString(t, (getWidth() - fm.stringWidth(t)) / 2, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
        g.dispose();
    }
}
