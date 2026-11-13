package client;

import common.Role;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;

/**
 * 담당: 동건
 * 하는 일: 제목줄: 역할과 위치 라벨, 남은 시간
 * 주차: 11주차
 * 크기는 UiStyle.WINDOW_W x TITLE_H
 */
public class TopBar extends JPanel {
    private final JLabel place = new JLabel(" ");
    private final JLabel title = new JLabel("COOP DEFUSE");
    private final JLabel timer = new JLabel("--:--");
    private Role role;

    public TopBar() {
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(UiStyle.WINDOW_W, UiStyle.TITLE_H));
        setBackground(UiStyle.BG);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.LINE),
                BorderFactory.createEmptyBorder(10, UiStyle.PAD, 10, UiStyle.PAD)));

        place.setFont(UiStyle.mono(Font.PLAIN, 12));
        place.setForeground(UiStyle.SUBTEXT);
        title.setFont(UiStyle.sans(Font.BOLD, 24));
        title.setForeground(UiStyle.TEXT);

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.add(place);
        left.add(title);

        timer.setFont(UiStyle.mono(Font.BOLD, 32));
        timer.setForeground(UiStyle.ACCENT);

        add(left, BorderLayout.WEST);
        add(timer, BorderLayout.EAST);
    }

    /** 역할을 정한다. 전문가는 INFO 색으로 표시. */
    public void setRole(Role role) {
        this.role = role;
        place.setForeground(role == Role.EXPERT ? UiStyle.INFO : UiStyle.ACCENT);
        setPlace("대기실");
    }

    /** 위치 라벨 (예: "복도", "로비"). */
    public void setPlace(String where) {
        String r = role == null ? "" : (role == Role.DEFUSER ? "DEFUSER 해체반" : "EXPERT 전문가");
        place.setText(r + "  ·  " + where);
    }

    public void setTitleText(String text) {
        title.setText(text);
    }

    /** 남은 시간(초)을 mm:ss 로 표시. 1분 이하면 빨간색. */
    public void setTime(int sec) {
        if (sec < 0) sec = 0;
        timer.setText(String.format("%02d:%02d", sec / 60, sec % 60));
        timer.setForeground(sec <= 60 ? UiStyle.DANGER : UiStyle.ACCENT);
    }
}
