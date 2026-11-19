package client;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * 담당: 하늘
 * 하는 일: 보안실 화면: 카드키 획득, 나가기 (피그마 03)
 * 주차: 12주차
 * 해체반이 보안실에 들어가면 HallPanel이 맵 자리(568x430)에 이 화면을 띄운다.
 * 카드키는 서버가 입장할 때 준다. 이 화면은 보여 주기와 나가기(/exit)만 한다.
 */
public class SecurityPanel extends JPanel {
    private final JButton exitBtn = new JButton("보안실 나가기  →");

    /** onExit: 나가기 버튼을 눌렀을 때 (HallPanel이 /exit 를 보낸다) */
    public SecurityPanel(Runnable onExit) {
        setLayout(null);
        setPreferredSize(new Dimension(UiStyle.MAP_AREA_W, UiStyle.MAP_AREA_H));
        setBackground(UiStyle.PANEL);

        exitBtn.setFont(UiStyle.sans(Font.BOLD, 16));
        exitBtn.setBackground(UiStyle.ACCENT);
        exitBtn.setForeground(UiStyle.BG);
        exitBtn.setFocusPainted(false);
        exitBtn.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        exitBtn.setBounds(146, 340, 276, 40);
        exitBtn.addActionListener(e -> onExit.run());
        add(exitBtn);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setFont(UiStyle.mono(Font.BOLD, 12));
        g.setColor(UiStyle.ACCENT);
        g.drawString("SECURITY / ACCESS CONTROL", 24, 32);

        // 카드키 그림 (피그마 03: 위아래 두 칸짜리 노란 카드)
        int cx = 126, cy = 92, cw = 316, ch = 176;
        g.setColor(UiStyle.ACCENT);
        g.fillRoundRect(cx, cy, cw, ch, 14, 14);
        g.setColor(UiStyle.PANEL);
        g.fillRect(cx, cy + 60, cw, 28);
        g.setColor(UiStyle.BG);
        g.setFont(UiStyle.mono(Font.BOLD, 16));
        g.drawString("TIMEOUT", cx + 24, cy + 38);
        g.drawString("LEVEL 01 / ALL ROOMS", cx + 24, cy + 136);

        g.setColor(UiStyle.TEXT);
        g.setFont(UiStyle.sans(Font.BOLD, 24));
        String done = "카드키 획득 완료";
        int w = g.getFontMetrics().stringWidth(done);
        g.drawString(done, (UiStyle.MAP_AREA_W - w) / 2, 316);
    }
}
