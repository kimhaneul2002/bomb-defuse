package server;

import common.Protocol;
import common.Role;
import common.Room;
import common.WireColor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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
    private final OfficeLogic office;   // 사무실 회로 (동건)

    public MissionLogic(GameServer server, GameState state, BombLogic bomb) {
        this.server = server;
        this.state = state;
        this.mission = state.getMission();
        this.bomb = bomb;
        this.office = new OfficeLogic(server, state, bomb);
    }

    /** 1초마다 (TickThread). 사무실 회로 제한 시간. */
    public void tickSecond() {
        office.tickSecond();
    }

    /** 해체반이 방에 들어왔을 때. 그 방의 문제를 만들어 두 화면에 보낸다. */
    public synchronized void startRoom(Room room) {
        switch (room) {
            case LOBBY:
                startLobby();
                break;
            case WAREHOUSE:
                startWarehouse();
                break;
            case OFFICE:
                office.start();
                break;
            default:
                GameServer.log(room + " 에는 미니게임이 없습니다");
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
        if (room == Room.OFFICE) {
            office.press(answer);   // 사무실은 스위치 하나씩 (/submit A)
            return;
        }
        if (room == Room.LOBBY) {
            if (!mission.hasLobby()) return;
            if (mission.isCleared(room)) {
                error(role, "이미 연 금고입니다");
                return;
            }
            if (!answer.matches("\\d{" + LOBBY_LEN + "}")) {
                error(role, "숫자 " + LOBBY_LEN + "자리를 입력하세요");
                return;
            }
            judge(room, mission.isLobbyAnswer(answer), answer);
        } else if (room == Room.WAREHOUSE) {
            if (!mission.hasWarehouse()) return;
            if (mission.isCleared(room)) {
                error(role, "이미 해독한 신호입니다");
                return;
            }
            String word = answer.replace(" ", "");
            if (word.codePointCount(0, word.length()) != WAREHOUSE_LEN) {
                error(role, WAREHOUSE_LEN + "글자 단어를 입력하세요");
                return;
            }
            judge(room, mission.isWarehouseAnswer(word), word);
        } else {
            error(role, "지금 있는 곳에서는 답을 낼 수 없습니다");
        }
    }

    /** 맞으면 /clear 방 색 (두 화면에), 틀리면 /mistake 실수수 (두 화면에) */
    private void judge(Room room, boolean correct, String answer) {
        if (correct) {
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

    // ================= 창고 모스: 신호 -> 글자 =================

    /** 창고 답 글자 수 */
    public static final int WAREHOUSE_LEN = 3;
    /** 부호표에 싣는 글자 수 (정답 3글자 + 헷갈리게 하는 글자 5개) */
    private static final int WAREHOUSE_TABLE = 8;
    /** 정답 후보 단어 (세 글자, 한 단어 안에 같은 글자 없음). 부호표의 다른 글자도 여기서 뽑는다. */
    private static final String[] WAREHOUSE_WORDS = {
            "서버실", "사무실", "보안실", "관제실", "경비원", "카드키",
            "비상구", "손전등", "전화기", "금고문", "폭발물", "해체반"
    };

    /**
     * 처음 들어갈 때 문제를 만들고, 다시 들어오면 같은 문제를 다시 보낸다.
     *  해체반: /puzzle WAREHOUSE 보상전선색 신호1 신호2 신호3      (신호는 ".-" 처럼 . 짧게, - 길게)
     *  전문가: /manual WAREHOUSE 글자 신호 글자 신호 ... (8쌍)
     */
    private void startWarehouse() {
        if (!mission.hasWarehouse()) makeWarehouse();

        String[] signals = mission.getWarehouseSignals();
        Object[] puzzle = new Object[2 + signals.length];
        puzzle[0] = Room.WAREHOUSE;
        puzzle[1] = mission.getWire(Room.WAREHOUSE);
        System.arraycopy(signals, 0, puzzle, 2, signals.length);
        server.sendTo(Role.DEFUSER, Protocol.make(Protocol.PUZZLE, puzzle));

        List<Object> manual = new ArrayList<>();
        manual.add(Room.WAREHOUSE);
        for (Map.Entry<String, String> e : mission.getWarehouseTable().entrySet()) {
            manual.add(e.getKey());
            manual.add(e.getValue());
        }
        server.sendTo(Role.EXPERT, Protocol.make(Protocol.MANUAL, manual.toArray()));

        if (mission.isCleared(Room.WAREHOUSE)) {
            server.broadcast(Protocol.make(Protocol.CLEAR, Room.WAREHOUSE, mission.getWire(Room.WAREHOUSE)));
        }
    }

    /** 단어 하나를 고르고, 그 세 글자와 다른 글자 5개에 서로 다른 신호(1~3칸)를 붙인다. */
    private void makeWarehouse() {
        List<String> words = new ArrayList<>(List.of(WAREHOUSE_WORDS));
        Collections.shuffle(words);
        String word = words.get(0);
        String[] letters = word.split("");

        // 부호표 글자: 정답 글자 + 다른 단어의 글자 중 겹치지 않는 것
        Set<String> others = new LinkedHashSet<>();
        for (String w : words) for (String c : w.split("")) others.add(c);
        for (String c : letters) others.remove(c);
        List<String> decoys = new ArrayList<>(others);
        Collections.shuffle(decoys);
        List<String> chars = new ArrayList<>(List.of(letters));
        chars.addAll(decoys.subList(0, WAREHOUSE_TABLE - letters.length));
        Collections.shuffle(chars);   // 표 순서에서 정답이 드러나지 않게

        // 신호 후보: . - 를 1~3칸 이은 것 14개 중 8개
        List<String> codes = new ArrayList<>();
        for (int len = 1; len <= 3; len++) {
            for (int b = 0; b < (1 << len); b++) {
                StringBuilder sb = new StringBuilder();
                for (int i = len - 1; i >= 0; i--) sb.append((b >> i & 1) == 0 ? Protocol.DOT : Protocol.DASH);
                codes.add(sb.toString());
            }
        }
        Collections.shuffle(codes);

        Map<String, String> table = new LinkedHashMap<>();
        for (int i = 0; i < chars.size(); i++) table.put(chars.get(i), codes.get(i));
        String[] signals = new String[letters.length];
        for (int i = 0; i < letters.length; i++) signals[i] = table.get(letters[i]);

        mission.setWarehouse(signals, table, word);
        GameServer.log("창고 문제: " + String.join(" ", signals) + " (정답 " + word + ")");
    }
}
