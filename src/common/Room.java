package common;

/** 방 이름. 메시지에서는 name() 그대로 보낸다. */
public enum Room {
    LOBBY,       // 로비 (하) - 금고 기호 변환
    WAREHOUSE,   // 창고 (중) - 모스 신호 해독
    OFFICE,      // 사무실 (상) - 회로 스위치
    SECURITY,    // 보안실 - 카드키
    SERVER       // 서버실 - 전문가가 있는 곳 (해체반은 입장 불가)
}
