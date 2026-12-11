# 人员状态变更400错误修复说明

## 问题描述
前端在执行人员状态变更操作时，后端返回400错误（Request failed with status code 400）。

## 根本原因
前端发送的JSON字段名与后端DTO期望的字段名不匹配：

### 前端发送的字段
```json
{
  "personnelStatus": "RESIGNED",
  "changeReason": "个人原因",
  "resignationReason": "寻求更好的发展机会",
  "resignationDate": "2025-11-01"
}
```

### 后端原DTO期望的字段
```java
private PersonnelStatus status;  // 期望 "status"
private String reason;           // 期望 "reason"
```

## 修复方案

### 1. 更新 PersonnelStatusUpdateDTO
- 添加 `@JsonProperty` 注解实现字段名映射
- 新增 `resignationReason` 和 `resignationDate` 字段以支持完整的离职信息

```java
@JsonProperty("personnelStatus")
private PersonnelStatus status;

@JsonProperty("changeReason")
private String reason;

private String resignationReason;
private Date resignationDate;
```

### 2. 更新 UserService
- 添加重载方法 `updatePersonnelStatus`，支持完整的离职信息参数
- 保留原方法以保持向后兼容
- 使用前端提供的离职日期，如果未提供则使用当前日期
- 修正验证逻辑：变更原因（changeReason）必填，离职原因（resignationReason）仅在离职时必填

### 3. 更新 UserController
- 调用新的Service方法，传递完整的离职信息（包括离职原因和离职日期）

## 测试验证
创建了 `PersonnelStatusUpdateDTOTest` 测试类，验证：
- ✅ 前端JSON能正确反序列化为DTO对象
- ✅ 字段映射正确（personnelStatus → status, changeReason → reason）
- ✅ 离职信息字段正确处理
- ✅ 非离职状态时可选字段为null

测试结果：**3个测试全部通过**

## 影响范围
- ✅ 向后兼容：保留了原有的Service方法签名
- ✅ 前端无需修改：通过后端适配解决问题
- ✅ 数据完整性：支持完整的离职信息（原因+日期）
- ✅ 验证逻辑优化：区分变更原因和离职原因的必填规则

## 相关文件
- `oa-backend/src/main/java/com/example/simpleoa/dto/PersonnelStatusUpdateDTO.java`
- `oa-backend/src/main/java/com/example/simpleoa/service/UserService.java`
- `oa-backend/src/main/java/com/example/simpleoa/controller/UserController.java`
- `oa-backend/src/test/java/com/example/simpleoa/dto/PersonnelStatusUpdateDTOTest.java`

## 使用说明
修复后，前端可以按照以下格式发送请求：

### 离职操作
```json
{
  "personnelStatus": "RESIGNED",
  "changeReason": "个人原因",
  "resignationReason": "寻求更好的发展机会",
  "resignationDate": "2025-11-01"
}
```

### 其他状态变更
```json
{
  "personnelStatus": "ACTIVE",
  "changeReason": "试用期考核通过，正式转正"
}
```

## 部署步骤
1. 重新编译后端：`mvn clean compile`
2. 重启后端服务
3. 前端无需修改，直接测试状态变更功能

