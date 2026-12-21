package mypack.ebeans;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Date;

@Entity
@Table(name = "ChatMessage")
public class ChatMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MessageID")
    private Integer messageId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "SessionID", referencedColumnName = "SessionID")
    private ChatSession session;

    @Column(name = "Sender", nullable = false, length = 20)
    private String sender; // CUSTOMER, GUEST, BOT, STAFF

    @Lob
    @Column(name = "MessageContent", nullable = false)
    private String messageContent;

    @Column(name = "SentAt", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date sentAt = new Date();

    public ChatMessage() {}
    public Integer getMessageId() { return messageId; }
    public void setMessageId(Integer messageId) { this.messageId = messageId; }
    public ChatSession getSession() { return session; }
    public void setSession(ChatSession session) { this.session = session; }
    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }
    public String getMessageContent() { return messageContent; }
    public void setMessageContent(String messageContent) { this.messageContent = messageContent; }
    public Date getSentAt() { return sentAt; }
    public void setSentAt(Date sentAt) { this.sentAt = sentAt; }
}
