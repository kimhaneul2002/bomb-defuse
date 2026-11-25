package server;

import common.Protocol;
import common.Role;
import common.Room;
import common.WireColor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 담당: 동건
 * 하는 일: 방에 들어갔을 때 미니게임 시작, 로비 금고와 창고 모스의 문제 만들기와 정답 판정
 * 주차: 12주차(로비), 13주차(창고, 사무실)
 * 하늘 쪽 FieldLogic이 문 앞 확인(카드키, CCTV)을 끝낸 뒤 startRoom을 부른다.
 * 사무실(OFFICE)은 OfficeLogic(동건)으로 넘긴다.
 *
 * 문제는 해체반에게만(/puzzle), 매뉴얼은 전문가에게만(/manual) 보낸다. 정답은 어느 쪽에도 보내지 않는다.
 */
public class MissionLogic {
    private final GameServer server;
    private final GameState state;
    private final MissionState mission;
    private final BombLogic bomb;   // 실수 3번이면 실패 판정

    public MissionLogic(GameServer server, GameState state, BombLogic bomb) {
        this.server = server;
        this.state = state;
        this.mission = state.getMission();
        this.bomb = bomb;
    }

    /** 해체반이 방에 들어왔을 때. 그 방의 문제를 만들어 두 화면에 보낸다. */
    public synchronized void startRoom(Room room) {
        switch (room) {
            case LOBBY:
                startLobby();
                break;
            default:
                // 13주차: WAREHOUSE(모스), OFFICE(OfficeLogic)
                GameServer.log(room + " 미니게임은 아직 없습니다 (13주차)");
        }
    }

    // ================= 로비 금고: 기호 -> 숫자 =================

    /**
     * 처음 들어갈 때 문제를 만들고, 다시 들어오면 같은 문제를 다시 보낸다.
     *  해체반: /puzzle LOBBY 보상전선색 기호1 기호2 기호3 기호4
     *  전문가: /manual LOBBY 기호 숫자 기호 숫자 ... (6쌍)
     */
    private void startLobby() {
        if (!mission.hasLobby()) makeLobby();

        String[] symbols = mission.getLobbySymbols();
        Object[] puzzle = new Object[2 + symbols.length];
        puzzle[0] = Room.LOBBY;
        puzzle[1] = mission.getWire(Room.LOBBY);
        System.arraycopy(symbols, 0, puzzle, 2, symbols.length);
        server.sendTo(Role.DEFUSER, Protocol.make(Protocol.PUZZLE, puzzle));

        List<Object> manual = new ArrayList<>();
        manual.add(Room.LOBBY);
        for (Map.Entry<String, Integer> e : mission.getLobbyTable().entrySet()) {
            manual.add(e.getKey());
            manual.add(e.getValue());
        }
        server.sendTo(Role.EXPERT, Protocol.make(Protocol.MANUAL, manual.toArray()));

        // 이미 푼 방에 다시 들어오면 열린 상태로 보이게 한다
        if (mission.isCleared(Room.LOBBY)) {
            server.broadcast(Protocol.make(Protocol.CLEAR, Room.LOBBY, mission.getWire(Room.LOBBY)));
        }
    }

    // ================= 답 제출 =================

    /**
     * /submit 답 : 해체반이 지금 들어가 있는 방의 답을 판정한다.
     *  맞으면 /clear 방 색 (두 화면에), 틀리면 /mistake 실수수 (두 화면에).
     */
    public synchronized void submit(Role role, String answer) {
        if (role != Role.DEFUSER) {
            error(role, "답은 해체반만 낼 수 있습니다");
            return;
        }
        Room room = state.getField().getInRoom();
        if (room != Room.LOBBY) {   // 13주차: WAREHOUSE, OFFICE
            error(role, "지금 있는 곳에서는 답을 낼 수 없습니다");
            return;
        }
        if (!mission.hasLobby()) return;
        if (mission.isCleared(room)) {
            error(role, "이미 연 금고입니다");
            return;
        }
        if (!answer.matches("\\d{" + LOBBY_LEN + "}")) {
            error(role, "숫자 " + LOBBY_LEN + "자리를 입력하세요");
            return;
        }

        if (mission.isLobbyAnswer(answer)) {
            WireColor wire = mission.getWire(room);
            mission.addWire(room, wire);
            GameServer.log(room + " 클리어, 전선 " + wire);
            server.broadcast(Protocol.make(Protocol.CLEAR, room, wire));
        } else {
            int n = mission.addMistake();
            GameServer.log(room + " 오답 " + answer + ", 실수 " + n);
            bomb.mistake(n);   // /mistake n, 3번이면 /result lose mistake
        }
    }

    private void error(Role role, String reason) {
        server.sendTo(role, Protocol.make(Protocol.ERROR, reason));
    }

    /** 기호 6개에 서로 다른 숫자(1~9)를 붙이고, 그중 4개를 골라 문제로 낸다. */
    private void makeLobby() {
        List<Integer> digits = new ArrayList<>();
        for (int d = 1; d <= 9; d++) digits.add(d);
        Collections.shuffle(digits);

        Map<String, Integer> table = new LinkedHashMap<>();
        for (int i = 0; i < Protocol.LOBBY_SYMBOLS.length; i++) {
            table.put(Protocol.LOBBY_SYMBOLS[i], digits.get(i));
        }

        List<String> pick = new ArrayList<>(List.of(Protocol.LOBBY_SYMBOLS));
        Collections.shuffle(pick);
        String[] symbols = pick.subList(0, LOBBY_LEN).toArray(new String[0]);

        StringBuilder answer = new StringBuilder();
        for (String s : symbols) answer.append(table.get(s));

        mission.setLobby(symbols, table, answer.toString());
        GameServer.log("로비 문제: " + String.join(" ", symbols) + " (정답 " + answer + ")");
    }

    /** 로비 금고 답 자릿수 */
    public static final int LOBBY_LEN = 4;
}
