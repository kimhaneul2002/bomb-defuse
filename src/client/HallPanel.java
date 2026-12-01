package client;

import common.Constants;
import common.MapData;
import common.Protocol;
import common.Role;
import common.Room;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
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
 * 하는 일: 복도 맵(가운데 792x430 영역: 맵 568x430 + 오른쪽 칸 208x430), 키 입력, 해체반 시야(마름모, 5칸).
 *          EXPERT로 만들면 시야 제한 없이 전체 맵(경비, CCTV 위치 포함)을 보여 준다.
 * 주차: 11주차(맵, 이동, 방 입장), 12주차(문 잠금, 경비, 들킴, 보안실), 13주차(시야 5칸, CCTV, 이미지)
 * 타일은 UiStyle.TILE(24px). 처음에는 서버 없이 혼자 띄워서 색 사각형으로 확인한다.
 * 동건의 GameClient(해체반 복도 카드)와 ExpertPanel(관제 탭)이 new HallPanel(역할)로 만든다. 생성자 모양은 바꾸지 않는다.
 *
 * 화면은 서버가 보낸 값(/pos /enter /exit /locked /guard /caught)대로만 그린다.
 * 키를 누르면 서버에 /move 를 보낼 뿐이다. 혼자 테스트(main)할 때는 sender 가 없어서 화면 안에서 바로 움직인다.
 */
public class HallPanel extends JPanel {
    private static final int T = UiStyle.TILE;
    private static final int MAP_PX_W = Constants.MAP_W * T;   // 528
    private static final int MAP_PX_H = Constants.MAP_H * T;   // 384
    // 맵 영역(568x430) 가운데에 맵을 놓는다
    private static final int OX = (UiStyle.MAP_AREA_W - MAP_PX_W) / 2;
    private static final int OY = (UiStyle.MAP_AREA_H - MAP_PX_H) / 2;
    private static final int SIDE_X = UiStyle.MAP_AREA_W + UiStyle.GAP;
    private static final int CAUGHT_SHOW_MS = 2500;   // "들켰습니다" 보이는 시간

    private final Role role;
    private Consumer<String> sender;          // 서버로 보내기 (없으면 혼자 테스트 모드)
    private Runnable chatFocus;               // Enter 를 누르면 채팅 입력칸으로
    private final SecurityPanel security;     // 보안실 화면 (해체반만, 맵 자리에 띄움)
    private final CctvPanel cctvPanel;        // CCTV 목록과 끄기 버튼 (전문가만, 오른쪽 칸에 넣음)

    // 서버가 보내 준 값 (EDT에서만 읽고 쓴다)
    private int dx = MapData.START_X, dy = MapData.START_Y;   // 해체반 위치
    private Room inRoom = null;                               // 들어가 있는 방
    private boolean locked = true;                            // 로비, 창고, 사무실 문 잠김
    private int gx = -1, gy = -1, gdir = 1;                   // 경비 (아직 안 받았으면 -1)
    private boolean caughtShow = false;                       // 들킴 안내를 보이는 중
    private int cx = -1, cy = -1;                             // 들킨 자리 (안내하는 동안 표시)
    private String caughtBy = "";                             // 들킨 원인 (경비, CCTV 1 ...)
    private String facing = "down";                           // 해체반이 바라보는 쪽 (이미지 고르기)
    private final Room[] cctvRoom = new Room[Constants.CCTV_COUNT];   // CCTV 위치 (전문가만 받는다)
    private final boolean[] cctvOn = new boolean[Constants.CCTV_COUNT];
    private int blocked = 0;                                  // 이 번호 CCTV 앞에서 대기 중 (0이면 없음)
    private final Timer caughtTimer;

    public HallPanel(Role role) {
        this.role = role;
        setLayout(null);   // 보안실 화면을 맵 자리에 직접 놓는다
        setPreferredSize(new Dimension(UiStyle.MAP_AREA_W + UiStyle.GAP + UiStyle.SIDE_W, UiStyle.MAP_AREA_H));
        setBackground(UiStyle.BG);
        setFocusable(true);

        security = new SecurityPanel(() -> send(Protocol.make(Protocol.EXIT)));
        security.setBounds(0, 0, UiStyle.MAP_AREA_W, UiStyle.MAP_AREA_H);
        security.setVisible(false);
        add(security);

        cctvPanel = new CctvPanel(this::send);
        cctvPanel.setBounds(SIDE_X + 16, 176, CctvPanel.W, CctvPanel.H);
        cctvPanel.setVisible(role == Role.EXPERT);
        add(cctvPanel);

        caughtTimer = new Timer(CAUGHT_SHOW_MS, e -> {
            caughtShow = false;
            repaint();
        });
        caughtTimer.setRepeats(false);

        // 키는 둘 다 받는다 (Enter 채팅은 둘 다, 이동은 해체반만)
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) { onKey(e.getKeyCode()); }
        });
        // 다른 곳을 누른 뒤에는 맵을 한 번 누르면 다시 키로 움직인다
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
        if (x > dx) facing = "right";
        else if (x < dx) facing = "left";
        else if (y < dy) facing = "up";
        else if (y > dy) facing = "down";
        dx = x;
        dy = y;
        repaint();
    }

    /** /enter 방 이면 그 방, /exit 이면 null */
    public void setRoom(Room room) {
        inRoom = room;
        security.setVisible(role == Role.DEFUSER && room == Room.SECURITY);
        repaint();
        if (room == null) requestFocusInWindow();
    }

    public Room getRoom() { return inRoom; }

    /** /locked on|off */
    public void setLocked(boolean on) {
        locked = on;
        repaint();
    }

    /** /guard x y 방향 */
    public void setGuard(int x, int y, int dir) {
        gx = x;
        gy = y;
        gdir = dir;
        repaint();
    }

    /** /cctv 번호 방 on|off 꺼진남은초 재사용남은초 (전문가만 받는다) */
    public void setCctv(int n, Room room, boolean on, int offSec, int coolSec) {
        if (n < 1 || n > Constants.CCTV_COUNT) return;
        cctvRoom[n - 1] = room;
        cctvOn[n - 1] = on;
        cctvPanel.set(n, room, on, offSec, coolSec);
        repaint();
    }

    /** /blocked 번호 이면 그 번호, /blocked off 면 0 */
    public void setBlocked(int n) {
        blocked = n;
        cctvPanel.setBlocked(n);
        repaint();
    }

    /** /caught 원인 : 들킴 안내를 잠깐 보여 준다. 위치와 잠금은 뒤따라 오는 /pos, /locked 가 바꾼다. */
    public void showCaught(String cause) {
        caughtBy = cause;
        blocked = 0;
        cctvPanel.setBlocked(0);
        cx = dx;   // /pos 18 14 가 오기 전 마지막 위치 = 들킨 자리
        cy = dy;
        setRoom(null);
        caughtShow = true;
        caughtTimer.restart();
        repaint();
    }

    // ================= 키 입력 =================

    private void onKey(int key) {
        if (key == KeyEvent.VK_ENTER) {
            if (chatFocus != null) chatFocus.run();
            return;
        }
        if (role != Role.DEFUSER) return;
        if (inRoom != null) {
            // 임시: 방 화면(동건 12주차)이 붙기 전까지 Q로 나온다. 보안실은 나가기 버튼도 있다.
            if (key == KeyEvent.VK_Q) send(Protocol.make(Protocol.EXIT));
            return;
        }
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
            Room r = Room.valueOf(m.rest);
            if (r == Room.SECURITY) setLocked(false);
            if (r == Room.SECURITY || !locked) setRoom(r);
        } else if (Protocol.EXIT.equals(m.cmd)) {
            setRoom(null);
        } else if (Protocol.CCTV_OFF.equals(m.cmd)) {
            int n = Integer.parseInt(m.rest);
            setCctv(n, cctvRoom[n - 1], false, Constants.CCTV_OFF_SEC, Constants.CCTV_COOLDOWN_SEC);
        }
        requestFocusInWindow();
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
        for (MapData.Deco d : MapData.DECOS) drawDeco(g, d, OX + d.x * T, OY + d.y * T);
        drawBlocks(g);
        if (role == Role.EXPERT) drawCctv(g);   // 해체반은 CCTV를 못 본다
        drawGuard(g);
        if (role == Role.DEFUSER) drawFog(g);   // 시야 밖은 어둡게 (경비도 가려진다)
        drawDefuser(g);

        g.setFont(UiStyle.mono(Font.PLAIN, 11));
        g.setColor(UiStyle.SUBTEXT);
        g.drawString("B1 / CORRIDOR   8 LANES", OX, OY + MAP_PX_H + 16);

        // 해체반이 보안실 말고 다른 방에 있을 때 (방 화면은 동건 12주차)
        if (role == Role.DEFUSER && inRoom != null && inRoom != Room.SECURITY) drawInRoom(g);
        if (caughtShow) drawCaught(g);
        drawSide(g);
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    /** 색을 어둡게 (UiStyle 색에서 만든다) */
    private static Color dim(Color c) {
        return new Color(c.getRed() / 4, c.getGreen() / 4, c.getBlue() / 4);
    }

    /** 로비, 창고, 사무실 문인가 */
    private static boolean isMissionRoom(Room r) {
        return r == Room.LOBBY || r == Room.WAREHOUSE || r == Room.OFFICE;
    }

    private void drawTiles(Graphics2D g) {
        for (int y = 0; y < Constants.MAP_H; y++) {
            for (int x = 0; x < Constants.MAP_W; x++) {
                int k = MapData.tile(x, y);
                int px = OX + x * T, py = OY + y * T;
                if (k == MapData.HALL) {
                    drawFloor(g, x, y, px, py);
                } else if (k == MapData.PARTITION) {
                    MapData.Deco d = MapData.decoAt(x, y);
                    if (d != null && Images.get(d.image) != null) {
                        drawFloor(g, x, y, px, py);   // 벽 그림은 칸을 다 그린 뒤 위에 따로
                    } else {
                        // 그림이 없을 때: 바닥보다 진한 색 + 윗면 밝은 선
                        g.setColor(WALL_FILL);
                        g.fillRect(px, py, T, T);
                        g.setColor(WALL_EDGE);
                        g.drawRect(px, py, T - 1, T - 1);
                        if (MapData.tile(x, y - 1) != MapData.PARTITION) {
                            g.setColor(UiStyle.LINE);
                            g.fillRect(px, py, T, 4);
                        }
                    }
                } else if (k == MapData.DECO) {
                    drawFloor(g, x, y, px, py);   // 장식 그림은 칸을 다 그린 뒤 위에 따로 (옆 칸에 가려지지 않게)
                } else if (k == MapData.DOOR) {
                    Room r = MapData.doorAt(x, y);
                    boolean red = r == Room.SERVER || (isMissionRoom(r) && locked);
                    if (Images.draw(g, red ? "door_closed.png" : "door_open.png", px, py, T)) {
                        // 그림만으로는 잠김이 잘 안 보여서 문 아래에 색 띠 (빨강 잠김, 초록 열림)
                        g.setColor(red ? UiStyle.DANGER : UiStyle.ACCENT);
                        g.fillRect(px + 3, py + T - 3, T - 6, 3);
                    } else {
                        g.setColor(red ? UiStyle.DANGER : UiStyle.ACCENT);
                        g.fillRect(px + 2, py + 4, T - 4, T - 8);
                    }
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
                if (role == Role.EXPERT) {
                    g.setFont(UiStyle.sans(Font.BOLD, 12));
                    g.drawString("해체반 있음", px + w - 76, py + 22);
                }
            }
            g.setColor(UiStyle.TEXT);
            g.setFont(UiStyle.sans(Font.BOLD, 14));
            g.drawString(b.name, px + 10, py + 22);
            g.setFont(UiStyle.sans(Font.PLAIN, 11));
            boolean lockedRoom = isMissionRoom(b.room) && locked;
            g.setColor(server || lockedRoom ? UiStyle.DANGER : UiStyle.SUBTEXT);
            g.drawString(sub(b.room), px + 10, py + 42);
        }
    }

    private String sub(Room r) {
        if (r == null) return "진입 지점";
        switch (r) {
            case LOBBY: return locked ? "LOW · LOCKED" : "LOW · ACCESS";
            case WAREHOUSE: return locked ? "MID · LOCKED" : "MID · ACCESS";
            case OFFICE: return locked ? "HIGH · LOCKED" : "HIGH · ACCESS";
            case SECURITY: return "카드키";
            default: return "해체반 입장 불가";
        }
    }

    /** 칸막이 벽 색: 바닥(BG)보다 진하게 */
    private static final Color WALL_FILL = new Color(0x050B12);
    private static final Color WALL_EDGE = new Color(0x22344A);

    private void drawFloor(Graphics2D g, int x, int y, int px, int py) {
        if (!Images.draw(g, (x + y) % 2 == 0 ? "floor_a.png" : "floor_b.png", px, py, T)) {
            g.setColor(UiStyle.BG);
            g.fillRect(px, py, T, T);
            g.setColor(UiStyle.LINE);
            g.drawRect(px, py, T, T);
        }
    }

    /**
     * 복도 물건 그리기. 벽은 덮는 칸(w x h)에 꽉 차게, 소품은 그림 비율대로 칸 바닥에 맞춰
     * 위로 조금 솟게 그린다 (서 있는 물건처럼 보이게). 그림이 없으면 소품은 진한 상자 (벽은 drawTiles 가 칠함).
     */
    private void drawDeco(Graphics2D g, MapData.Deco d, int px, int py) {
        java.awt.image.BufferedImage img = Images.get(d.image);
        if (img == null) {
            if (!d.wall) {
                g.setColor(UiStyle.LINE);
                g.fillRoundRect(px + 2, py + 2, T - 4, T - 4, 6, 6);
            }
            return;
        }
        int w, h, x, y;
        if (d.wall) {
            w = T * d.w; h = T * d.h; x = px; y = py;
        } else {
            h = T + T / 2;                                   // 칸보다 반 칸 크게
            w = Math.min(T, h * img.getWidth() / img.getHeight());
            x = px + (T - w) / 2;
            y = py + T - h + 1;
        }
        if (d.flip) g.drawImage(img, x + w, y, -w, h, null);
        else g.drawImage(img, x, y, w, h, null);
    }

    /** 해체반 시야: 해체반에서 |dx|+|dy| 가 5칸보다 먼 복도·문 칸을 어둡게 덮는다 (마름모 모양) */
    private void drawFog(Graphics2D g) {
        g.setColor(alpha(UiStyle.BG, 225));
        for (int y = 0; y < Constants.MAP_H; y++) {
            for (int x = 0; x < Constants.MAP_W; x++) {
                int k = MapData.tile(x, y);
                if (k != MapData.HALL && k != MapData.DOOR && k != MapData.PARTITION && k != MapData.DECO) continue;
                if (inVision(x, y)) continue;
                g.fillRect(OX + x * T, OY + y * T, T, T);
            }
        }
    }

    /** 해체반 시야 안인가 (마름모, VISION_RADIUS 칸) */
    private boolean inVision(int x, int y) {
        return Math.abs(x - dx) + Math.abs(y - dy) <= Constants.VISION_RADIUS;
    }

    /** CCTV (전문가 화면): 문 옆에 카메라, 문 바로 앞 가로 3칸이 감시 범위. 켜져 있으면 빨강, 꺼지면 점선 */
    private void drawCctv(Graphics2D g) {
        for (int i = 0; i < Constants.CCTV_COUNT; i++) {
            Room r = cctvRoom[i];
            if (r == null) continue;
            int x = MapData.doorX(r), y = MapData.doorY(r);
            int px = OX + x * T, py = OY + y * T;
            boolean top = y == MapData.TOP_DOOR_Y;
            int zx = px - T, zy = OY + MapData.frontY(r) * T;   // 감시 범위: 문 앞 줄, 가로 3칸
            if (cctvOn[i]) {
                g.setColor(alpha(UiStyle.DANGER, 80));
                g.fillRect(zx, zy, 3 * T, T);
                g.setColor(UiStyle.DANGER);
                g.drawRect(zx, zy, 3 * T - 1, T - 1);
            } else {
                g.setColor(UiStyle.SUBTEXT);
                g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{3, 3}, 0));
                g.drawRect(zx, zy, 3 * T - 1, T - 1);
                g.setStroke(new BasicStroke(1));
            }
            // 카메라: 문 옆 방 상자 위에 (위쪽 방은 문 위, 아래쪽 방은 문 아래)
            int cxp = px - T, cyp = top ? py - T + 4 : py + T - 4;
            if (!Images.draw(g, "cctv.png", cxp, cyp, T)) {
                g.setColor(cctvOn[i] ? UiStyle.DANGER : UiStyle.SUBTEXT);
                g.fillRoundRect(cxp + 3, cyp + 6, T - 6, T - 12, 4, 4);
            }
            g.setFont(UiStyle.mono(Font.BOLD, 11));
            g.setColor(cctvOn[i] ? UiStyle.DANGER : UiStyle.SUBTEXT);
            g.drawString(String.valueOf(i + 1), cxp - 8, cyp + 15);
        }
    }

    /** 경비: 몸 1칸 + 바라보는 쪽 손전등 2칸 */
    private void drawGuard(Graphics2D g) {
        if (gx < 0) return;
        boolean fog = role == Role.DEFUSER;   // 해체반은 시야 안에 있는 칸만 보인다
        g.setColor(alpha(UiStyle.DANGER, 150));
        for (int i = 1; i <= Constants.GUARD_LIGHT; i++) {
            int lx = gx + gdir * i;
            if (lx < Constants.HALL_LEFT || lx > Constants.HALL_RIGHT) continue;
            if (fog && !inVision(lx, gy)) continue;
            g.fillRect(OX + lx * T + 1, OY + gy * T + 1, T - 1, T - 1);
        }
        if (fog && !inVision(gx, gy)) return;
        int px = OX + gx * T, py = OY + gy * T;
        if (Images.draw(g, gdir > 0 ? "guard_right.png" : "guard_left.png", px, py, T)) return;
        g.setColor(UiStyle.DANGER);
        g.fillRoundRect(px + 3, py + 3, T - 6, T - 6, 6, 6);
        g.setColor(UiStyle.BG);
        // 바라보는 쪽 표시
        int ex = gdir > 0 ? px + T - 9 : px + 6;
        g.fillOval(ex, py + 9, 4, 4);
    }

    private void drawDefuser(Graphics2D g) {
        if (inRoom != null) return;   // 방 안이면 복도에 안 그린다
        int px = OX + dx * T, py = OY + dy * T;
        if (!Images.draw(g, "defuser_" + facing + ".png", px, py, T)) {
            g.setColor(UiStyle.ACCENT);
            g.fillOval(px + 3, py + 3, T - 6, T - 6);
            g.setColor(UiStyle.BG);
            g.drawOval(px + 3, py + 3, T - 6, T - 6);
        }
        if (blocked > 0) {
            // CCTV 앞에서 대기 중: 해체반 둘레에 빨간 테두리
            g.setColor(UiStyle.DANGER);
            g.setStroke(new BasicStroke(2));
            g.drawOval(px, py, T, T);
            g.setStroke(new BasicStroke(1));
        }
        g.setFont(UiStyle.sans(Font.PLAIN, 11));
        g.setColor(UiStyle.ACCENT);
        String label = role == Role.DEFUSER ? "나" : "해체반";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(label, px + (T - fm.stringWidth(label)) / 2, py + T + 12);
    }

    /** 방 화면(동건 12주차)이 붙기 전까지 쓰는 임시 안내 */
    private void drawInRoom(Graphics2D g) {
        g.setColor(alpha(UiStyle.BG, 200));
        g.fillRect(0, 0, UiStyle.MAP_AREA_W, UiStyle.MAP_AREA_H);
        g.setColor(UiStyle.ACCENT);
        g.setFont(UiStyle.sans(Font.BOLD, 24));
        g.drawString(MapData.nameOf(inRoom) + " 안", 40, 190);
        g.setColor(UiStyle.SUBTEXT);
        g.setFont(UiStyle.sans(Font.PLAIN, 16));
        g.drawString("이 방 화면은 동건 13주차에 붙습니다.", 40, 222);
        g.drawString("Q: 나가기 (임시)", 40, 248);
    }

    /** 들킴 안내 (피그마 05). 해체반은 가운데 큰 상자, 전문가는 아래쪽 띠 */
    private void drawCaught(Graphics2D g) {
        // 들킨 자리를 빨간 테두리로 남겨서 어디서 걸렸는지 보이게 한다
        if (cx >= 0) {
            g.setColor(UiStyle.DANGER);
            g.setStroke(new BasicStroke(3));
            g.drawRect(OX + cx * T + 1, OY + cy * T + 1, T - 2, T - 2);
            g.setStroke(new BasicStroke(1));
        }
        // 안내는 복도를 가리지 않게 아래쪽(보안실·서버실·건물 밖 줄)에 띄운다
        if (role == Role.DEFUSER) {
            int x = OX, y = OY + 12 * T + 4, w = MAP_PX_W, h = 4 * T - 6;
            g.setColor(dim(UiStyle.DANGER).brighter());
            g.fillRoundRect(x, y, w, h, 10, 10);
            g.setColor(UiStyle.DANGER);
            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.drawString("DETECTED", x + 20, y + 24);
            g.setColor(UiStyle.TEXT);
            g.setFont(UiStyle.sans(Font.BOLD, 26));
            g.drawString("들켰습니다.", x + 20, y + 58);
            g.setFont(UiStyle.sans(Font.PLAIN, 14));
            g.drawString(caughtBy + "에 들킴 · 건물 밖으로 복귀 · 남은 시간은 유지됩니다.", x + 20, y + 82);
        } else {
            int x = OX, y = OY + 13 * T + 2, w = MAP_PX_W, h = 3 * T - 4;
            g.setColor(dim(UiStyle.DANGER).brighter());
            g.fillRoundRect(x, y, w, h, 8, 8);
            g.setColor(UiStyle.TEXT);
            g.setFont(UiStyle.sans(Font.PLAIN, 15));
            g.drawString("해체반 발각 (" + caughtBy + ") · 진행 초기화, CCTV 위치 변경", x + 16, y + h / 2 + 6);
        }
    }

    private void drawSide(Graphics2D g) {
        int x = SIDE_X, w = UiStyle.SIDE_W, h = UiStyle.SIDE_H;
        g.setColor(UiStyle.PANEL);
        g.fillRect(x, 0, w, h);
        int tx = x + 16;

        if (role == Role.DEFUSER) {
            String title, l1, l2;
            if (caughtShow) {
                title = "다시 침투하세요"; l1 = "카드키와 미션이"; l2 = "초기화되었습니다.";
            } else if (blocked > 0) {
                title = "문 앞 CCTV 감시 중"; l1 = "전문가가 CCTV " + blocked + "을(를) 끌 때까지"; l2 = "움직일 수 없습니다.";
            } else if (inRoom == Room.SECURITY) {
                title = "출입 권한 확보"; l1 = "카드키를 얻었습니다."; l2 = "이제 세 방에 들어갈 수 있습니다.";
            } else if (inRoom != null) {
                title = MapData.nameOf(inRoom) + " 미션"; l1 = "전문가의 매뉴얼을 듣고"; l2 = "문제를 푸세요.";
            } else if (locked) {
                title = "먼저 보안실로"; l1 = "카드키가 있어야"; l2 = "세 미션 방에 들어갈 수 있습니다.";
            } else {
                title = "다음 방으로 이동"; l1 = "전문가의 안내에 따라"; l2 = "경비를 피해 이동하세요.";
            }
            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.setColor(UiStyle.ACCENT);
            g.drawString("OBJECTIVE", tx, 28);
            g.setFont(UiStyle.sans(Font.BOLD, 18));
            g.setColor(caughtShow || blocked > 0 ? UiStyle.DANGER : UiStyle.TEXT);
            g.drawString(title, tx, 64);
            g.setFont(UiStyle.sans(Font.PLAIN, 13));
            g.setColor(UiStyle.SUBTEXT);
            g.drawString(l1, tx, 94);
            g.drawString(l2, tx, 114);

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
            g.drawString("해체반 위치", tx, 56);
            g.setFont(UiStyle.mono(Font.PLAIN, 14));
            g.setColor(UiStyle.ACCENT);
            g.drawString(inRoom == null ? "(" + dx + ", " + dy + ")" : MapData.nameOf(inRoom) + " 안", tx, 78);
            g.setFont(UiStyle.sans(Font.BOLD, 18));
            g.setColor(UiStyle.TEXT);
            g.drawString("경비 위치", tx, 108);
            g.setFont(UiStyle.mono(Font.PLAIN, 14));
            g.setColor(UiStyle.DANGER);
            g.drawString(gx < 0 ? "-" : "(" + gx + ", " + gy + ") " + (gdir > 0 ? "→" : "←"), tx, 130);
            g.setFont(UiStyle.sans(Font.PLAIN, 13));
            g.setColor(locked ? UiStyle.DANGER : UiStyle.ACCENT);
            g.drawString(locked ? "방 잠김 · 카드키 없음" : "방 열림 · 카드키 있음", tx, 158);
            // 176 ~ 348: CctvPanel (CCTV 1, 2 와 끄기 버튼)
            g.setColor(UiStyle.SUBTEXT);
            g.drawString("Enter  채팅", tx, 380);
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
            p.setGuard(5, 7, 1);
            p.setCctv(1, Room.LOBBY, true, 0, 0);
            p.setCctv(2, Room.OFFICE, true, 0, 0);
            f.setContentPane(p);
            f.pack();
            f.setResizable(false);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            p.requestFocusInWindow();
        });
    }
}
