package server;

import common.Room;
import common.WireColor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 담당: 동건
 * 하는 일: 방별 문제와 정답, 모은 전선, 실수 횟수를 담는다. 전선과 실수는 여기서만 센다.
 * 주차: 12주차
 * 하늘 쪽 FieldLogic이 들켰을 때 reset()을 부른다. 이름과 모양을 바꾸면 하늘에게 알린다.
 *
 * UserService 스레드와 TickThread가 같이 만지므로 값을 읽고 바꾸는 메서드는 모두 synchronized.
 * 문제는 MissionLogic이 만들어 여기에 넣는다. 정답은 서버 안에만 두고 클라이언트에 보내지 않는다.
 */
public class MissionState {
    /** 방마다 클리어하면 받는 전선 색 (판마다 무작위, 서로 다름) */
    private final Map<Room, WireColor> roomWire = new EnumMap<>(Room.class);
    /** 클리어한 방과 얻은 전선 색 */
    private final Map<Room, WireColor> collected = new EnumMap<>(Room.class);
    /** 실수 횟수 (들켜도 유지, 새 게임에서만 0) */
    private int mistakes = 0;
    /** 폭탄에서 자른 전선 */
    private final EnumSet<WireColor> cut = EnumSet.noneOf(WireColor.class);

    // ---- 로비 금고 (처음 들어갈 때 MissionLogic이 만든다. 없으면 null) ----
    private String[] lobbySymbols;              // 해체반 화면에 보이는 기호 4개
    private Map<String, Integer> lobbyTable;    // 전문가 매뉴얼: 기호 6개 -> 숫자
    private String lobbyAnswer;                 // 정답 숫자 4자리

    public MissionState() {
        newGame();
    }

    /** 새 게임: 문제를 비우고 방별 전선 색을 새로 정한다. (GameState.reset 에서 부른다) */
    public synchronized void newGame() {
        clearProblems();
        mistakes = 0;
    }

    private void clearProblems() {
        List<WireColor> colors = new ArrayList<>(List.of(WireColor.values()));
        Collections.shuffle(colors);
        roomWire.clear();
        collected.clear();
        cut.clear();
        roomWire.put(Room.LOBBY, colors.get(0));
        roomWire.put(Room.WAREHOUSE, colors.get(1));
        roomWire.put(Room.OFFICE, colors.get(2));
        lobbySymbols = null;
        lobbyTable = null;
        lobbyAnswer = null;
    }

    /** 그 방을 클리어하면 받는 전선 색 */
    public synchronized WireColor getWire(Room room) {
        return roomWire.get(room);
    }

    // ================= 로비 금고 =================

    public synchronized boolean hasLobby() {
        return lobbyAnswer != null;
    }

    /** MissionLogic이 만든 로비 문제를 넣는다. */
    public synchronized void setLobby(String[] symbols, Map<String, Integer> table, String answer) {
        lobbySymbols = symbols.clone();
        lobbyTable = new LinkedHashMap<>(table);
        lobbyAnswer = answer;
    }

    /** 해체반에게 보여 줄 기호 4개 (복사본) */
    public synchronized String[] getLobbySymbols() {
        return lobbySymbols == null ? null : lobbySymbols.clone();
    }

    /** 전문가 매뉴얼 변환표 (복사본) */
    public synchronized Map<String, Integer> getLobbyTable() {
        return lobbyTable == null ? null : new LinkedHashMap<>(lobbyTable);
    }

    /** 제출한 답이 로비 정답과 같은지 (12주차 ②에서 /submit 판정에 쓴다) */
    public synchronized boolean isLobbyAnswer(String answer) {
        return lobbyAnswer != null && lobbyAnswer.equals(answer);
    }

    // ================= 전선, 실수 =================

    /** 방 하나를 클리어해서 전선을 얻었을 때. 이미 클리어한 방이면 false. */
    public synchronized boolean addWire(Room room, WireColor color) {
        if (collected.containsKey(room)) return false;
        collected.put(room, color);
        return true;
    }

    public synchronized boolean isCleared(Room room) {
        return collected.containsKey(room);
    }

    /** 지금까지 모은 전선 색 (복사본) */
    public synchronized Map<Room, WireColor> getCollected() {
        return new EnumMap<>(collected);
    }

    // ================= 폭탄 =================

    public enum CutResult { OK, BAD, ALREADY }

    /** 전선 하나를 자른다. 모은 색이면 OK, 아니면 BAD, 이미 잘랐으면 ALREADY. */
    public synchronized CutResult cut(WireColor c) {
        if (!cut.add(c)) return CutResult.ALREADY;
        return collected.containsValue(c) ? CutResult.OK : CutResult.BAD;
    }

    /** 모은 색을 모두 잘랐는지 (모은 전선이 다 있을 때만 true) */
    public synchronized boolean allCut() {
        return collected.size() >= common.Constants.WIRES_TO_COLLECT && cut.containsAll(collected.values());
    }

    /** 틀렸을 때 실수 +1. 늘어난 실수 횟수를 돌려준다. */
    public synchronized int addMistake() {
        return ++mistakes;
    }

    public synchronized int getMistakes() {
        return mistakes;
    }

    /** 들켰을 때: 미션, 전선, 정답을 모두 새로 정한다. (실수 횟수와 남은 시간은 유지) */
    public synchronized void reset() {
        clearProblems();   // 방별 전선 색 새로, 모은 전선·자른 전선·문제 비우기 (다음 입장 때 새 문제)
    }
}
