package client;

import common.Constants;
import common.MapData;
import common.Protocol;
import common.Room;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.function.Consumer;

/**
 * 담당: 하늘
 * 하는 일: 전문가 관제 탭의 CCTV 목록, 끄기 버튼, 쿨타임 표시
 * 주차: 13주차
 * HallPanel(EXPERT)이 오른쪽 정보 칸 안에 직접 넣는다. 값은 서버가 보낸 /cctv 대로만 보여 준다.
 * 끌 수 있는지는 서버가 판정한다. 여기 버튼은 /cctvoff 번호를 보낼 뿐이다.
 */
public class CctvPanel extends JPanel {
    public static final int W = UiStyle.SIDE_W - 32, H = 172;
    private static final int ROW_H = 80;

    private final Consumer<String> sender;
    private final JButton[] offBtn = new JButton[Constants.CCTV_COUNT];

    // 서버가 보내 준 값 (EDT)
    private final Room[] room = new Room[Constants.CCTV_COUNT];
    private final boolean[] on = new boolean[Constants.CCTV_COUNT];
    private final int[] offSec = new int[Constants.CCTV_COUNT];
    private final int[] coolSec = new int[Constants.CCTV_COUNT];
    private int blocked = 0;   // 해체반이 이 번호 CCTV 앞에서 기다리는 중 (0이면 없음)

    public CctvPanel(Consumer<String> sender) {
        this.sender = sender;
        setLayout(null);
        setOpaque(false);
        setPreferredSize(new Dimension(W, H));
        for (int i = 0; i < Constants.CCTV_COUNT; i++) {
            int n = i + 1;
            JButton b = new JButton("끄기");
            b.setFont(UiStyle.sans(Font.BOLD, 13));
            b.setFocusable(false);   // 버튼이 키 입력(Enter 채팅)을 가져가지 않게
            b.setFocusPainted(false);
            b.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            b.setBounds(W - 84, i * ROW_H + 36, 84, 28);
            b.addActionListener(e -> sender.accept(Protocol.make(Protocol.CCTV_OFF, n)));
            offBtn[i] = b;
            add(b);
            on[i] = true;
        }
        refresh();
    }

    /** /cctv 번호 방 on|off 꺼진남은초 재사용남은초 */
    public void set(int n, Room r, boolean isOn, int off, int cool) {
        int i = n - 1;
        if (i < 0 || i >= Constants.CCTV_COUNT) return;
        room[i] = r;
        on[i] = isOn;
        offSec[i] = off;
        coolSec[i] = cool;
        refresh();
    }

    /** /blocked 번호 | off */
    public void setBlocked(int n) {
        blocked = n;
        repaint();
    }

    private void refresh() {
        for (int i = 0; i < Constants.CCTV_COUNT; i++) {
            JButton b = offBtn[i];
            boolean ready = coolSec[i] == 0 && room[i] != null;
            b.setEnabled(ready);
            b.setText(ready ? "끄기" : (room[i] == null ? "-" : coolSec[i] + "초"));
            b.setBackground(ready ? UiStyle.INFO : UiStyle.LINE);
            b.setForeground(ready ? UiStyle.BG : UiStyle.SUBTEXT);
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int i = 0; i < Constants.CCTV_COUNT; i++) {
            int y = i * ROW_H;
            boolean warn = blocked == i + 1;
            g.setColor(UiStyle.BG);
            g.fillRoundRect(0, y, W, ROW_H - 8, 8, 8);
            if (warn) {
                g.setColor(UiStyle.DANGER);
                g.drawRoundRect(0, y, W - 1, ROW_H - 9, 8, 8);
            }
            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.setColor(UiStyle.INFO);
            g.drawString("CCTV " + (i + 1), 10, y + 20);
            g.setFont(UiStyle.sans(Font.PLAIN, 13));
            g.setColor(UiStyle.TEXT);
            g.drawString(room[i] == null ? "-" : MapData.nameOf(room[i]) + " 입구", 72, y + 20);

            g.setFont(UiStyle.sans(Font.BOLD, 13));
            if (on[i]) {
                g.setColor(UiStyle.DANGER);
                g.drawString("● 감시 중", 10, y + 54);
            } else {
                g.setColor(UiStyle.ACCENT);
                g.drawString("○ 꺼짐 " + offSec[i] + "초", 10, y + 54);
            }
            if (warn) {
                g.setFont(UiStyle.sans(Font.PLAIN, 11));
                g.setColor(UiStyle.DANGER);
                g.drawString("해체반 대기 중", 10, y + 68);
            }
        }
    }
}
