package common;

/** 게임 진행 상태. */
public enum GamePhase {
    WAITING,   // 접속 대기 (두 명이 모일 때까지)
    PLAYING,   // 진행 중
    WIN,       // 해체 성공
    LOSE       // 해체 실패 (시간 종료 또는 실수 3회)
}
