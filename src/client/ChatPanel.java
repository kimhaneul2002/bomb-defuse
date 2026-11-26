package client;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.util.function.Consumer;

/**
 * 담당: 동건
 * 하는 일: 채팅 기록, 입력칸, 전송 버튼
 * 주차: 11주차
 * 크기는 UiStyle.CHAT_W x CHAT_H
 */
public class ChatPanel extends JPanel {
    private final JTextArea log = new JTextArea();
    private final JTextField input = new JTextField();
    private final JButton send = new FlatButton("전송");
    private final Consumer<String> sender;
    private Runnable afterSend;   // 보낸 뒤 할 일 (해체반은 맵으로 포커스를 돌린다)

    /** sender: 입력한 내용을 받아 서버로 보내는 함수 (GameClient 가 넘긴다). */
    public ChatPanel(Consumer<String> sender) {
        this.sender = sender;
        setLayout(new BorderLayout(8, 4));
        setPreferredSize(new Dimension(UiStyle.CHAT_W, UiStyle.CHAT_H));
        setBackground(UiStyle.PANEL);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiStyle.LINE),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)));

        JLabel head = new JLabel("TEAM COMMS");
        head.setFont(UiStyle.mono(Font.BOLD, 12));
        head.setForeground(UiStyle.SUBTEXT);

        log.setEditable(false);
        log.setLineWrap(true);
        log.setFont(UiStyle.sans(Font.PLAIN, 13));
        log.setBackground(UiStyle.PANEL);
        log.setForeground(UiStyle.TEXT);
        JScrollPane scroll = new JScrollPane(log);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(UiStyle.PANEL);

        input.setFont(UiStyle.sans(Font.PLAIN, 13));
        input.setBackground(UiStyle.BG);
        input.setForeground(UiStyle.TEXT);
        input.setCaretColor(UiStyle.TEXT);
        input.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiStyle.LINE),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)));

        send.setFont(UiStyle.sans(Font.BOLD, 13));
        send.setBackground(UiStyle.ACCENT);
        send.setForeground(UiStyle.BG);
        send.setFocusPainted(false);

        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setOpaque(false);
        bottom.add(input, BorderLayout.CENTER);
        bottom.add(send, BorderLayout.EAST);

        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(head, BorderLayout.NORTH);
        center.add(scroll, BorderLayout.CENTER);

        add(center, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        input.addActionListener(e -> submit());
        send.addActionListener(e -> submit());
    }

    private void submit() {
        String text = input.getText().trim();
        if (text.isEmpty()) return;
        // 한 줄에 메시지 하나이므로 줄바꿈은 공백으로 바꾼다.
        sender.accept(text.replace('\n', ' ').replace('\r', ' '));
        input.setText("");
        if (afterSend != null) afterSend.run();
    }

    /** 채팅을 보낸 뒤 실행할 동작 (예: 복도 맵으로 키 입력 돌려주기) */
    public void setAfterSend(Runnable r) {
        afterSend = r;
    }

    /** 채팅 한 줄 추가 */
    public void appendChat(String who, String text) {
        append(who + ": " + text);
    }

    /** 알림 한 줄 추가 (접속, 오류 등) */
    public void appendSystem(String text) {
        append("[알림] " + text);
    }

    private void append(String line) {
        if (log.getDocument().getLength() > 0) log.append("\n");
        log.append(line);
        log.setCaretPosition(log.getDocument().getLength());
    }

    public void focusInput() {
        input.requestFocusInWindow();
    }
}
