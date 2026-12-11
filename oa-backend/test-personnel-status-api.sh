#!/bin/bash

# 人员状态变更API测试脚本
# 用于验证修复后的API是否正常工作

BASE_URL="http://localhost:8080"
API_ENDPOINT="/api/users"

echo "=========================================="
echo "人员状态变更API测试"
echo "=========================================="
echo ""

# 颜色定义
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 测试1: 离职状态变更（包含完整信息）
echo -e "${YELLOW}测试1: 离职状态变更${NC}"
echo "请求: PATCH ${API_ENDPOINT}/1/personnel-status"
echo "数据:"
cat << EOF
{
  "personnelStatus": "RESIGNED",
  "changeReason": "个人原因",
  "resignationReason": "寻求更好的发展机会",
  "resignationDate": "2025-11-01"
}
EOF
echo ""
echo "执行命令:"
echo "curl -X PATCH ${BASE_URL}${API_ENDPOINT}/1/personnel-status \\"
echo "  -H 'Content-Type: application/json' \\"
echo "  -d '{\"personnelStatus\":\"RESIGNED\",\"changeReason\":\"个人原因\",\"resignationReason\":\"寻求更好的发展机会\",\"resignationDate\":\"2025-11-01\"}'"
echo ""
echo "=========================================="
echo ""

# 测试2: 转正状态变更
echo -e "${YELLOW}测试2: 试用期转正${NC}"
echo "请求: PATCH ${API_ENDPOINT}/2/personnel-status"
echo "数据:"
cat << EOF
{
  "personnelStatus": "ACTIVE",
  "changeReason": "试用期考核通过，正式转正"
}
EOF
echo ""
echo "执行命令:"
echo "curl -X PATCH ${BASE_URL}${API_ENDPOINT}/2/personnel-status \\"
echo "  -H 'Content-Type: application/json' \\"
echo "  -d '{\"personnelStatus\":\"ACTIVE\",\"changeReason\":\"试用期考核通过，正式转正\"}'"
echo ""
echo "=========================================="
echo ""

# 测试3: 停职状态变更
echo -e "${YELLOW}测试3: 停职状态变更${NC}"
echo "请求: PATCH ${API_ENDPOINT}/3/personnel-status"
echo "数据:"
cat << EOF
{
  "personnelStatus": "SUSPENDED",
  "changeReason": "违反公司规定，暂时停职"
}
EOF
echo ""
echo "执行命令:"
echo "curl -X PATCH ${BASE_URL}${API_ENDPOINT}/3/personnel-status \\"
echo "  -H 'Content-Type: application/json' \\"
echo "  -d '{\"personnelStatus\":\"SUSPENDED\",\"changeReason\":\"违反公司规定，暂时停职\"}'"
echo ""
echo "=========================================="
echo ""

echo -e "${GREEN}提示：${NC}"
echo "1. 确保后端服务已启动（端口8080）"
echo "2. 需要有效的JWT token才能调用API"
echo "3. 将上述curl命令添加 -H 'Authorization: Bearer YOUR_TOKEN' 后执行"
echo "4. 或者在前端界面直接测试状态变更功能"
echo ""
