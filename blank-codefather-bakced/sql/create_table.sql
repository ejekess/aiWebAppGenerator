-- 库语句
create
database if not exists blank_code_father ;

use
blank_code_father ;


-- 用户表
create table if not exists user
(
    id
    bigint
    auto_increment
    comment
    'id'
    primary
    key,
    userAccount
    varchar
(
    256
) not null comment '账号',
    userPassword varchar
(
    512
) not null comment '密码',
    userName varchar
(
    256
) null comment '用户昵称',
    userAvatar varchar
(
    1024
) null comment '用户头像',
    userProfile varchar
(
    512
) null comment '用户简介',
    userRole varchar
(
    256
) default 'user' not null comment '用户角色：user/admin/ban',
    eidtorTime datetime default CURRENT_TIMESTAMP not null comment '编辑时间',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete tinyint default 0 not null comment '是否删除',
    unique key uk_userAccount
(
    userAccount
)
    index idx_userName
(
    userName
)
    ) comment '用户' collate = utf8mb4_unicode_ci;




-- 应用表
create table app
(
    id           bigint auto_increment comment 'id' primary key,
    appName      varchar(256)                       null comment '应用名称',
    cover        varchar(512)                       null comment '应用封面',
    initPrompt   text                               null comment '应用初始化的 prompt',
    codeGenType  varchar(64)                        null comment '代码生成类型（枚举）',
    deployKey    varchar(64)                        null comment '部署标识',
    deployedTime datetime                           null comment '部署时间',
    priority     int      default 0                 not null comment '优先级',
    userId       bigint                             not null comment '创建用户id',
    editTime     datetime default CURRENT_TIMESTAMP not null comment '编辑时间',
    createTime   datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime   datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete     tinyint  default 0                 not null comment '是否删除',
    UNIQUE KEY uk_deployKey (deployKey), -- 确保部署标识唯一
    INDEX idx_appName (appName),         -- 提升基于应用名称的查询性能
    INDEX idx_userId (userId)            -- 提升基于用户 ID 的查询性能
) comment '应用' collate = utf8mb4_unicode_ci;




-- 统一会话回合表
create table if not exists conversation_turn
(
    id           bigint comment 'id' primary key,
    app_id       bigint                             not null comment '应用Id',
    role         varchar(32)                        not null comment '消息角色 user/assistant',
    mode         varchar(32)                        not null comment '会话模式 chat/visual_edit',
    content_json json                               null comment '结构化内容块',
    plain_text   text                               null comment '可见文本投影',
    replay_json  json                               null comment '模型回放载荷',
    user_id      bigint                             not null comment '创建用户id',
    created_at   datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updated_at   datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    is_deleted   tinyint  default 0                 not null comment '是否删除',
    INDEX idx_conversation_turn_app_id (app_id),
    INDEX idx_conversation_turn_created_at (created_at),
    INDEX idx_conversation_turn_app_id_created_at (app_id, created_at)
) comment '统一对话回合' collate = utf8mb4_unicode_ci;
