package client;

import common.Constants;
import common.MapData;
import common.Protocol;
import common.Role;
import common.Room;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/**
 * 담당: 하늘
 * 하는 일: 복도 맵(가운데 840x430 영역: 맵 568x430 + 오른쪽 칸 248x430), 키 입력, 해체반 시야(마름모, 5칸).
 *          EXPERT로 만들면 시야 제한 없이 전체 맵(경비, CCTV 위치 포함)을 보여 준다.
 * 주차: 11주차 (맵, 이동, 방 입장) / 13주차 (시야 5칸, 이미지)
 * 타일은 UiStyle.TILE(24px). 처음에는 서버 없이 혼자 띄워서 색 사각형으로 확인한다.
 * 동건의 GameClient(해체반 복도 카드)와 ExpertPanel(관제 탭)이 new HallPanel(역할)로 만든다. 생성자 모양은 바꾸지 않는다.
 *
 * 화면은 서버가 보낸 값(/pos, /enter, /exit)대로만 그린다. 키를 누르면 서버에 /move 를 보낼 뿐이다.
 * 혼자 테스트(main)할 때는 sender 가 없어서 화면 안에서 바로 움직인다.
 */
public class HallPanel extends JPanel {
    private static final int T = UiStyle.TILE;
    private static final int MAP_PX_W = Constants.MAP_W * T;   // 528
    private static final int MAP_PX_H = Constants.MAP_H * T;   // 384
    // 맵 영역(568x430) 가운데에 맵을 놓는다
    private static final int OX = (UiStyle.MAP_AREA_W - MAP_PX_W) / 2;
    private static final int OY = (UiStyle.MAP_AREA_H - MAP_PX_H) / 2;
    private static final int SIDE_X = UiStyle.MAP_AREA_W + UiStyle.GAP;

    private final Role role;
    private Consumer<String> sender;          // 서버로 보내기 (없으면 혼자 테스트 모드)
    private Runnable chatFocus;               // Enter 를 누르면 채팅 입력칸으로

    // 서버가 보내 준 값 (EDT에서만 읽고 쓴다)
    private int dx = MapData.START_X, dy = MapData.START_Y;   // 해체반 위치
    private Room inRoom = null;                               // 들어가 있는 방

    public HallPanel(Role role) {
        this.role = role;
        setPreferredSize(new Dimension(UiStyle.MAP_AREA_W + UiStyle.GAP + UiStyle.SIDE_W, UiStyle.MAP_AREA_H));
        setBackground(UiStyle.BG);
        setFocusable(true);

        // 전문가도 Enter 로 채팅할 수 있게 키는 둘 다 받는다 (이동은 해체반만)
        {
            addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) { onKey(e.getKeyCode()); }
            });
        }
        // 채팅을 친 뒤에는 맵을 한 번 누르면 다시 키로 움직인다
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) { requestFocusInWindow(); }
        });
    }

    // ================= 밖에서 부르는 메서드 (ListenNetwork, EDT) =================

    /** 서버로 보낼 통로. ListenNetwork가 넣어 준다. */
    public void setSender(Consumer<String> sender) { this.sender = sender; }

    /** Enter 키를 눌렀을 때 채팅 입력칸으로 옮겨 가는 동작. ListenNetwork가 넣어 준다. */
    public void setChatFocus(Runnable chatFocus) { this.chatFocus = chatFocus; }

    /** /pos x y */
    public void setDefuser(int x, int y) {
        dx = x;
        dy = y;
        repaint();
    }

    /** /enter 방 이면 그 방, /exit 이면 null */
    public void setRoom(Room room) {
        inRoom = room;
        repaint();
        if (room == null) requestFocusInWindow();
    }

    public Room getRoom() { return inRoom; }

    // ================= 키 입력 (해체반만) =================

    private void onKey(int key) {
        if (key == KeyEvent.VK_ENTER) {
            if (chatFocus != null) chatFocus.run();
            return;
        }
        if (inRoom != null) {
            // 임시: 방 화면(동건 12주차)이 붙기 전까지 Q로 나온다
            if (key == KeyEvent.VK_Q) send(Protocol.make(Protocol.EXIT));
            return;
        }
        if (role != Role.DEFUSER) return;
        int nx = dx, ny = dy;
        switch (key) {
            case KeyEvent.VK_UP:    ny--; break;
            case KeyEvent.VK_DOWN:  ny++; break;
            case KeyEvent.VK_LEFT:  nx--; break;
            case KeyEvent.VK_RIGHT: nx++; break;
            case KeyEvent.VK_E: {
                Room r = MapData.doorAt(dx, dy);
                if (r != null && r != Room.SERVER) send(Protocol.make(Protocol.ENTER, r));
                return;
            }
            default: return;
        }
        if (!MapData.isWalkable(nx, ny)) return;   // 벽이면 보내지도 않는다 (최종 판정은 서버)
        send(Protocol.make(Protocol.MOVE, nx, ny));
    }

    private void send(String msg) {
        if (sender != null) {
            sender.accept(msg);
            return;
        }
        // 혼자 테스트 모드: 서버가 할 일을 흉내 낸다
        Protocol.Message m = Protocol.parse(msg);
        if (Protocol.MOVE.equals(m.cmd)) {
            String[] a = m.args();
            setDefuser(Integer.parseInt(a[0]), Integer.parseInt(a[1]));
        } else if (Protocol.ENTER.equals(m.cmd)) {
            setRoom(Room.valueOf(m.rest));
        } else if (Protocol.EXIT.equals(m.cmd)) {
            setRoom(null);
        }
    }

    // ================= 그리기 =================

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // 맵 영역 배경
        g.setColor(UiStyle.PANEL);
        g.fillRect(0, 0, UiStyle.MAP_AREA_W, UiStyle.MAP_AREA_H);

        drawTiles(g);
        drawBlocks(g);
        drawDefuser(g);
        // 13주차: 해체반 시야(마름모 5칸) 밖을 어둡게, 경비, CCTV

        g.setFont(UiStyle.mono(Font.PLAIN, 11));
        g.setColor(UiStyle.SUBTEXT);
        g.drawString("B1 / CORRIDOR   8 LANES", OX, OY + MAP_PX_H + 16);

        if (inRoom != null) drawInRoom(g);
        drawSide(g);
    }

    private void drawTiles(Graphics2D g) {
        for (int y = 0; y < Constants.MAP_H; y++) {
            for (int x = 0; x < Constants.MAP_W; x++) {
                int k = MapData.tile(x, y);
                int px = OX + x * T, py = OY + y * T;
                if (k == MapData.HALL) {
                    g.setColor(UiStyle.BG);
                    g.fillRect(px, py, T, T);
                    g.setColor(UiStyle.LINE);
                    g.drawRect(px, py, T, T);
                } else if (k == MapData.DOOR) {
                    Room r = MapData.doorAt(x, y);
                    g.setColor(r == Room.SERVER ? UiStyle.DANGER : UiStyle.ACCENT);
                    g.fillRect(px + 2, py + 4, T - 4, T - 8);
                }
            }
        }
    }

    private void drawBlocks(Graphics2D g) {
        for (MapData.Block b : MapData.BLOCKS) {
            int px = OX + b.x * T + 2, py = OY + b.y * T + 2;
            int w = b.w * T - 4, h = b.h * T - 4;
            boolean server = b.room == Room.SERVER;
            g.setColor(server ? dim(UiStyle.DANGER) : UiStyle.LINE);
            g.fillRoundRect(px, py, w, h, 8, 8);
            if (b.room != null && b.room == inRoom) {
                g.setColor(UiStyle.ACCENT);
                g.setStroke(new BasicStroke(2));
                g.drawRoundRect(px, py, w, h, 8, 8);
                g.setStroke(new BasicStroke(1));
            }
            g.setColor(UiStyle.TEXT);
            g.setFont(UiStyle.sans(Font.BOLD, 14));
            g.drawString(b.name, px + 10, py + 22);
            g.setFont(UiStyle.sans(Font.PLAIN, 11));
            g.setColor(server ? UiStyle.DANGER : UiStyle.SUBTEXT);
            g.drawString(sub(b.room), px + 10, py + 42);
        }
    }

    /** 색을 어둡게 (UiStyle 색에서 만든다) */
    private static Color dim(Color c) {
        return new Color(c.getRed() / 4, c.getGreen() / 4, c.getBlue() / 4);
    }

    private static String sub(Room r) {
        if (r == null) return "진입 지점";
        switch (r) {
            case LOBBY: return "LOW";
            case WAREHOUSE: return "MID";
            case OFFICE: return "HIGH";
            case SECURITY: return "카드키";
            default: return "해체반 입장 불가";
        }
    }

    private void drawDefuser(Graphics2D g) {
        if (inRoom != null) return;   // 방 안이면 복도에 안 그린다
        int px = OX + dx * T, py = OY + dy * T;
        g.setColor(UiStyle.ACCENT);
        g.fillOval(px + 3, py + 3, T - 6, T - 6);
        g.setColor(UiStyle.BG);
        g.drawOval(px + 3, py + 3, T - 6, T - 6);
        g.setFont(UiStyle.sans(Font.PLAIN, 11));
        g.setColor(UiStyle.ACCENT);
        String label = role == Role.DEFUSER ? "나" : "해체반";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(label, px + (T - fm.stringWidth(label)) / 2, py + T + 12);
    }

    /** 방 화면(동건 12주차)이 붙기 전까지 쓰는 임시 안내 */
    private void drawInRoom(Graphics2D g) {
        g.setColor(new Color(UiStyle.BG.getRed(), UiStyle.BG.getGreen(), UiStyle.BG.getBlue(), 200));
        g.fillRect(0, 0, UiStyle.MAP_AREA_W, UiStyle.MAP_AREA_H);
        g.setColor(UiStyle.ACCENT);
        g.setFont(UiStyle.sans(Font.BOLD, 24));
        g.drawString(MapData.nameOf(inRoom) + " 안", 40, 190);
        g.setColor(UiStyle.SUBTEXT);
        g.setFont(UiStyle.sans(Font.PLAIN, 16));
        g.drawString("방 화면은 12주차에 붙습니다.", 40, 222);
        if (role == Role.DEFUSER) g.drawString("Q: 나가기 (임시)", 40, 248);
    }

    private void drawSide(Graphics2D g) {
        int x = SIDE_X, w = UiStyle.SIDE_W, h = UiStyle.SIDE_H;
        g.setColor(UiStyle.PANEL);
        g.fillRect(x, 0, w, h);
        int tx = x + 16;

        if (role == Role.DEFUSER) {
            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.setColor(UiStyle.ACCENT);
            g.drawString("OBJECTIVE", tx, 28);
            g.setFont(UiStyle.sans(Font.BOLD, 18));
            g.setColor(UiStyle.TEXT);
            g.drawString(inRoom == null ? "복도를 이동하세요" : MapData.nameOf(inRoom) + " 미션", tx, 64);
            g.setFont(UiStyle.sans(Font.PLAIN, 13));
            g.setColor(UiStyle.SUBTEXT);
            g.drawString("전문가의 안내에 따라", tx, 94);
            g.drawString("경비를 피해 방으로 가세요.", tx, 114);

            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.setColor(UiStyle.ACCENT);
            g.drawString("CONTROLS", tx, 250);
            g.setFont(UiStyle.sans(Font.PLAIN, 13));
            g.setColor(UiStyle.TEXT);
            g.drawString("↑ ↓ ← →  이동", tx, 278);
            g.drawString("E  문 위에서 입장", tx, 298);
            g.drawString("Enter  채팅", tx, 318);
            g.setColor(UiStyle.SUBTEXT);
            g.drawString("채팅을 보내면 다시 맵으로", tx, 338);
            g.drawString("시야 / 주변 " + Constants.VISION_RADIUS + "칸", tx, 400);
        } else {
            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.setColor(UiStyle.INFO);
            g.drawString("SURVEILLANCE", tx, 28);
            g.setFont(UiStyle.sans(Font.BOLD, 18));
            g.setColor(UiStyle.TEXT);
            g.drawString("해체반 위치", tx, 64);
            g.setFont(UiStyle.mono(Font.PLAIN, 14));
            g.setColor(UiStyle.ACCENT);
            g.drawString(inRoom == null ? "(" + dx + ", " + dy + ")" : MapData.nameOf(inRoom) + " 안", tx, 90);
            g.setFont(UiStyle.sans(Font.PLAIN, 13));
            g.setColor(UiStyle.SUBTEXT);
            g.drawString("CCTV 목록은 13주차", tx, 130);
            g.drawString("Enter  채팅", tx, 160);
            g.drawString("차단 " + Constants.CCTV_OFF_SEC + "초 / 재사용 " + Constants.CCTV_COOLDOWN_SEC + "초", tx, 400);
        }
    }

    // ================= 혼자 테스트 =================

    /** 서버 없이 맵만 띄워 본다. 인자에 EXPERT 를 주면 전문가 화면. */
    public static void main(String[] args) {
        Role r = (args.length > 0 && "EXPERT".equals(args[0])) ? Role.EXPERT : Role.DEFUSER;
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("HallPanel 테스트 - " + r);
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            HallPanel p = new HallPanel(r);
            f.setContentPane(p);
            f.pack();
            f.setResizable(false);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            p.requestFocusInWindow();
        });
    }
}
