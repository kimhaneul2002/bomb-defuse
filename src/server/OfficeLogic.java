package server;

import common.Constants;
import common.GamePhase;
import common.Protocol;
import common.Role;
import common.Room;
import common.WireColor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 담당: 동건
 * 하는 일: 사무실 회로 게임: 3x3 램프판 문제 만들기, 스위치 연결표, 정답 판정, 누름 횟수·제한 시간
 * 주차: 13주차
 * MissionLogic.startRoom(OFFICE)에서 부른다. 맞으면 MissionState.addWire, 틀리면 MissionState.addMistake.
 *
 *  - 램프 9개(1~9), 스위치 5개(A~E). 스위치 하나는 정해진 램프 3개를 뒤집는다 (켜짐 <-> 꺼짐).
 *  - 해체반은 램프와 스위치만 보고, 어느 스위치가 어느 램프인지는 전문가 매뉴얼에만 있다.
 *  - 해체반이 스위치를 누르면 /submit 스위치 가 오고, 서버가 램프를 바꿔 /puzzle 로 다시 보낸다.
 *  - 램프가 모두 꺼지면 클리어. 누를 수 있는 횟수(OFFICE_MAX_PRESS)를 다 쓰거나
 *    제한 시간(OFFICE_TIME_SEC)이 지나면 실수 +1 하고 처음 상태로 다시 시작한다.
 *  - 제한 시간은 해체반이 사무실 안에 있을 때만 줄어든다. 다시 들어오면 처음 상태부터.
 *
 *  해체반: /puzzle OFFICE 보상색 램프9자리(1켜짐 0꺼짐) 누른횟수 최대횟수 남은초
 *  전문가: /manual OFFICE A 램프번호3개 B ... E ...      예) A 124 B 236 ...
 */
public class OfficeLogic {
    private static final int LAMPS = 9;
    private static final int ALL_OFF = 0;

    private final GameServer server;
    private final GameState state;
    private final MissionState mission;
    private final BombLogic bomb;
    private final Random random = new Random();

    public OfficeLogic(GameServer server, GameState state, BombLogic bomb) {
        this.server = server;
        this.state = state;
        this.mission = state.getMission();
        this.bomb = bomb;
    }

    /** 해체반이 사무실에 들어왔을 때. 문제가 없으면 만들고, 시도는 처음 상태부터. */
    public synchronized void start() {
        if (!mission.hasOffice()) make();
        if (!mission.isCleared(Room.OFFICE)) mission.restartOffice();
        sendPuzzle();

        List<Object> manual = new ArrayList<>();
        manual.add(Room.OFFICE);
        int[] masks = mission.getOfficeMasks();
        for (int i = 0; i < masks.length; i++) {
            manual.add(Protocol.OFFICE_SWITCHES[i]);
            manual.add(lampNumbers(masks[i]));
        }
        server.sendTo(Role.EXPERT, Protocol.make(Protocol.MANUAL, manual.toArray()));

        if (mission.isCleared(Room.OFFICE)) {
            server.broadcast(Protocol.make(Protocol.CLEAR, Room.OFFICE, mission.getWire(Room.OFFICE)));
        }
    }

    /** /submit 스위치(A~E) : 스위치 하나를 누른다. */
    public synchronized void press(String answer) {
        if (!mission.hasOffice()) return;
        if (mission.isCleared(Room.OFFICE)) {
            error("이미 꺼진 회로입니다");
            return;
        }
        int sw = List.of(Protocol.OFFICE_SWITCHES).indexOf(answer.trim().toUpperCase());
        if (sw < 0) {
            error("스위치는 A~E 중 하나입니다");
            return;
        }
        mission.pressOffice(sw);
        int[] now = mission.getOfficeNow();
        GameServer.log("사무실 스위치 " + Protocol.OFFICE_SWITCHES[sw] + " -> 램프 " + lampBits(now[0]) + " (" + now[1] + "번째)");

        if (now[0] == ALL_OFF) {
            sendPuzzle();   // 다 꺼진 램프판을 보여 준 뒤 클리어
            WireColor wire = mission.getWire(Room.OFFICE);
            mission.addWire(Room.OFFICE, wire);
            GameServer.log("OFFICE 클리어, 전선 " + wire);
            server.broadcast(Protocol.make(Protocol.CLEAR, Room.OFFICE, wire));
        } else if (now[1] >= Constants.OFFICE_MAX_PRESS) {
            sendPuzzle();
            fail("누른 횟수 초과");
        } else {
            sendPuzzle();
        }
    }

    /** 1초마다 (TickThread). 해체반이 사무실 안에서 풀고 있을 때만 시간이 줄어든다. */
    public synchronized void tickSecond() {
        if (!mission.hasOffice() || mission.isCleared(Room.OFFICE)) return;
        if (state.getField().getInRoom() != Room.OFFICE) return;
        if (mission.tickOffice() <= 0) fail("시간 초과");
    }

    /** 이번 시도 실패: 실수 +1 하고 처음 상태로 다시 */
    private void fail(String why) {
        int n = mission.addMistake();
        GameServer.log("OFFICE 실패 (" + why + "), 실수 " + n);
        bomb.mistake(n);   // /mistake n, 3번이면 /result lose mistake
        if (state.getPhase() != GamePhase.PLAYING) return;
        mission.restartOffice();
        sendPuzzle();
    }

    /** /puzzle OFFICE 색 램프9자리 누른횟수 최대횟수 남은초 (해체반에게) */
    private void sendPuzzle() {
        int[] now = mission.getOfficeNow();
        server.sendTo(Role.DEFUSER, Protocol.make(Protocol.PUZZLE, Room.OFFICE, mission.getWire(Room.OFFICE),
                lampBits(now[0]), now[1], Constants.OFFICE_MAX_PRESS, now[2]));
    }

    /**
     * 스위치 5개에 서로 다른 램프 3개씩을 정하고, 그중 2~3개를 누른 결과를 처음 램프로 쓴다.
     * 그래서 연결표대로 같은 스위치들을 한 번씩 누르면 모두 꺼진다.
     */
    private void make() {
        int[] masks = new int[Protocol.OFFICE_SWITCHES.length];
        int start;
        String solution;
        while (true) {
            List<Integer> used = new ArrayList<>();
            for (int i = 0; i < masks.length; i++) {
                int m;
                do {
                    m = randomMask();
                } while (used.contains(m));
                used.add(m);
                masks[i] = m;
            }
            List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3, 4));
            Collections.shuffle(order, random);
            int k = 2 + random.nextInt(2);   // 2개 또는 3개
            start = 0;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < k; i++) {
                start ^= masks[order.get(i)];
                sb.append(Protocol.OFFICE_SWITCHES[order.get(i)]);
            }
            solution = sb.toString();
            // 처음부터 다 꺼져 있거나, 스위치 하나로 끝나면 다시 뽑는다
            if (start != ALL_OFF && !used.contains(start)) break;
        }
        mission.setOffice(masks, start);
        GameServer.log("사무실 문제: 램프 " + lampBits(start) + " (예: " + solution + " 한 번씩)");
    }

    /** 9개 중 3개가 켜진 비트 */
    private int randomMask() {
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < LAMPS; i++) idx.add(i);
        Collections.shuffle(idx, random);
        return (1 << idx.get(0)) | (1 << idx.get(1)) | (1 << idx.get(2));
    }

    /** 비트 -> "110001101" (1번 램프가 맨 앞) */
    static String lampBits(int bits) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < LAMPS; i++) sb.append((bits >> i & 1) == 1 ? '1' : '0');
        return sb.toString();
    }

    /** 비트 -> "126" (켜진 램프 번호) */
    static String lampNumbers(int bits) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < LAMPS; i++) if ((bits >> i & 1) == 1) sb.append(i + 1);
        return sb.toString();
    }

    private void error(String reason) {
        server.sendTo(Role.DEFUSER, Protocol.make(Protocol.ERROR, reason));
    }
}
