package client;

import common.Constants;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;

/**
 * 담당: 동건
 * 하는 일: 성공과 실패 결과 화면
 * 주차: 12주차
 * /result win, /result lose time|mistake 를 받으면 보여 준다.
 *
 *  - 두 역할 모두 같은 화면이다 (11 해체 성공과 실패).
 *  - "대기실로 돌아가기": 브리핑 화면으로. "다시 도전하기": 브리핑으로 가면서 바로 /ready.
 *    두 사람이 모두 /ready 를 보내면 서버가 새 판을 시작한다 (/start).
 */
public class ResultPanel extends JPanel {
    private static final Color CELL = new Color(0x22364C);

    private boolean win;
    private final JLabel tag = label("", UiStyle.mono(Font.BOLD, 14), UiStyle.ACCENT);
    private final JLabel big = label("", UiStyle.sans(Font.BOLD, 56), UiStyle.TEXT);
    private final JLabel sub = label("", UiStyle.sans(Font.PLAIN, 18), UiStyle.SUBTEXT);
    private final JLabel[] statName = new JLabel[3];
    private final JLabel[] statValue = new JLabel[3];
    private final JLabel note = label("", UiStyle.sans(Font.PLAIN, 14), UiStyle.SUBTEXT);
    private final JButton lobbyBtn = new FlatButton("대기실로 돌아가기");
    private final JButton retryBtn = new FlatButton("다시 도전하기");

    public ResultPanel(Runnable onLobby, Runnable onRetry) {
        setLayout(null);
        setBackground(UiStyle.PANEL);
        setBorder(BorderFactory.createLineBorder(UiStyle.LINE));
        setPreferredSize(new Dimension(UiStyle.MAP_AREA_W + UiStyle.GAP + UiStyle.SIDE_W, UiStyle.MAP_AREA_H));

        add(at(tag, 32, 26, 400, 20));
        add(at(big, 32, 44, 700, 74));
        add(at(sub, 32, 120, UiStyle.CENTER_W - 64, 52));
        for (int i = 0; i < 3; i++) {
            JPanel box = new JPanel(null);
            box.setBackground(CELL);
            statName[i] = label("", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT);
            statValue[i] = label("", UiStyle.mono(Font.BOLD, 30), UiStyle.ACCENT);
            int bw = (UiStyle.CENTER_W - 64 - 32) / 3;   // 칸 3개, 사이 16
            box.add(at(statName[i], 14, 10, bw - 28, 18));
            box.add(at(statValue[i], 14, 34, bw - 28, 40));
            add(at(box, 32 + i * (bw + 16), 186, bw, 86));
        }
        add(at(note, 32, 290, UiStyle.CENTER_W - 64, 22));

        for (JButton b : new JButton[]{lobbyBtn, retryBtn}) {
            b.setFont(UiStyle.sans(Font.BOLD, 16));
            b.setFocusPainted(false);
            b.setHorizontalAlignment(JButton.LEFT);
            b.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
        }
        lobbyBtn.addActionListener(e -> onLobby.run());
        retryBtn.addActionListener(e -> onRetry.run());
        add(at(lobbyBtn, 32, 344, (UiStyle.CENTER_W - 80) / 2, 48));
        add(at(retryBtn, 48 + (UiStyle.CENTER_W - 80) / 2, 344, (UiStyle.CENTER_W - 80) / 2, 48));
    }

    /**
     * 결과를 채운다.
     * @param reason   실패 이유 (time, mistake). 성공이면 무시
     * @param timeLeft 남은 초
     * @param mistakes 실수 횟수
     * @param cutOk    맞게 자른 전선 수
     * @param wiresText 자른 전선 색 (예: "빨강 · 파랑 · 초록")
     */
    public void show(boolean win, String reason, int timeLeft, int mistakes, int cutOk, String wiresText) {
        this.win = win;
        Color main = win ? UiStyle.ACCENT : UiStyle.DANGER;
        tag.setText(win ? "MISSION COMPLETE" : "MISSION FAILED");
        tag.setForeground(main);
        big.setText(win ? "해체 성공" : "해체 실패");
        sub.setText(win ? "<html>당신의 한마디가,<br>마지막 1초를 지켰습니다.</html>"
                        : "<html>이번 작전은 여기까지.<br>다음 시도에는 더 빠르고 정확하게.</html>");

        stat(0, "남은 시간", String.format("%02d:%02d", Math.max(timeLeft, 0) / 60, Math.max(timeLeft, 0) % 60), main);
        stat(1, win ? "실수" : "누적 실수", mistakes + " / " + Constants.MAX_MISTAKES, main);
        if (win) stat(2, "올바른 절단", cutOk + " / " + Constants.WIRES_TO_COLLECT, main);
        else stat(2, "실패 사유", "mistake".equals(reason) ? "MISTAKE" : "TIMEOUT", main);

        note.setText(win ? wiresText + " 전선 해체 완료" : "실패 조건: 시간 종료 또는 실수 " + Constants.MAX_MISTAKES + "회 누적");

        // 성공이면 대기실, 실패면 다시 도전이 주 버튼
        primary(lobbyBtn, win);
        primary(retryBtn, !win);
        lobbyBtn.setEnabled(true);
        retryBtn.setEnabled(true);
        repaint();
    }

    /** 버튼을 누른 뒤 두 번 누르지 않게 */
    public void disableButtons() {
        lobbyBtn.setEnabled(false);
        retryBtn.setEnabled(false);
    }

    private void stat(int i, String name, String value, Color c) {
        statName[i].setText(name);
        statValue[i].setText(value);
        statValue[i].setForeground(c);
    }

    private static void primary(JButton b, boolean on) {
        b.setBackground(on ? UiStyle.ACCENT : UiStyle.LINE);
        b.setForeground(on ? UiStyle.BG : UiStyle.TEXT);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.setColor(win ? UiStyle.ACCENT : UiStyle.DANGER);
        g.fillRect(32, 10, getWidth() - 64, 3);   // 위쪽 색 줄
    }

    private static <T extends JComponent> T at(T c, int x, int y, int w, int h) {
        c.setBounds(x, y, w, h);
        return c;
    }

    private static JLabel label(String text, Font f, Color c) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        l.setForeground(c);
        return l;
    }
}
