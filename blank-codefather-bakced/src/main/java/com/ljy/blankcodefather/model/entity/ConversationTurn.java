package com.ljy.blankcodefather.model.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("conversation_turn")
public class ConversationTurn implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.None)
    private Long id;

    @Column("app_id")
    private Long appId;

    private String role;

    private String mode;

    @Column("content_json")
    private String contentJson;

    @Column("plain_text")
    private String plainText;

    @Column("replay_json")
    private String replayJson;

    @Column("user_id")
    private Long userId;

    @Column("created_at")
    private LocalDateTime createdAt;

    @Column("updated_at")
    private LocalDateTime updatedAt;

    @Column(value = "is_deleted", isLogicDelete = true)
    private Integer isDeleted;
}
