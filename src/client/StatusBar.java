package client;

import common.Constants;
import common.Room;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.EnumMap;
import java.util.Map;

/**
 * 담당: 동건
 * 하는 일: 상태 줄: 카드키, 로비, 창고, 사무실, 전선 n/3, 실수 n/3
 * 주차: 11주차 (틀), 12주차 (값 채우기)
 * 크기는 UiStyle.STATUS_W x STATUS_H. 카드키는 /locked off 를 받으면 ✓로 바꾼다.
 */
public class StatusBar extends JPanel {
    private final JLabel cardKey = cell();
    private final Map<Room, JLabel> rooms = new EnumMap<>(Room.class);
    private final JLabel wires = cell();
    private final JLabel mistakes = cell();

    public StatusBar() {
        setLayout(new GridLayout(1, 6, 8, 0));
        setPreferredSize(new Dimension(UiStyle.STATUS_W, UiStyle.STATUS_H));
        setBackground(UiStyle.PANEL);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiStyle.LINE),
                BorderFactory.createEmptyBorder(8, 16, 8, 16)));

        add(cardKey);
        for (Room r : new Room[]{Room.LOBBY, Room.WAREHOUSE, Room.OFFICE}) {
            JLabel l = cell();
            rooms.put(r, l);
            add(l);
        }
        add(wires);
        add(mistakes);
        resetAll();
    }

    private static JLabel cell() {
        JLabel l = new JLabel("", JLabel.CENTER);
        l.setFont(UiStyle.sans(Font.PLAIN, 16));
        l.setForeground(UiStyle.SUBTEXT);
        return l;
    }

    /** 처음 상태로 (들켰을 때나 새 게임). 실수는 유지하지 않으려면 setMistakes(0)도 부른다. */
    public void resetAll() {
        setCardKey(false);
        for (Room r : rooms.keySet()) setRoomCleared(r, false);
        setWires(0);
        setMistakes(0);
    }

    public void setCardKey(boolean has) {
        cardKey.setText("카드키 " + (has ? "✓" : "✗"));
        cardKey.setForeground(has ? UiStyle.ACCENT : UiStyle.SUBTEXT);
    }

    public void setRoomCleared(Room room, boolean cleared) {
        JLabel l = rooms.get(room);
        if (l == null) return;
        l.setText(roomName(room) + " " + (cleared ? "✓" : "·"));
        l.setForeground(cleared ? UiStyle.ACCENT : UiStyle.SUBTEXT);
    }

    public void setWires(int n) {
        wires.setText("전선 " + n + "/" + Constants.WIRES_TO_COLLECT);
        wires.setForeground(n >= Constants.WIRES_TO_COLLECT ? UiStyle.ACCENT : UiStyle.TEXT);
    }

    public void setMistakes(int n) {
        mistakes.setText("실수 " + n + "/" + Constants.MAX_MISTAKES);
        mistakes.setForeground(n > 0 ? UiStyle.DANGER : UiStyle.TEXT);
    }

    static String roomName(Room r) {
        switch (r) {
            case LOBBY: return "로비";
            case WAREHOUSE: return "창고";
            case OFFICE: return "사무실";
            case SECURITY: return "보안실";
            case SERVER: return "서버실";
            default: return r.name();
        }
    }
}
