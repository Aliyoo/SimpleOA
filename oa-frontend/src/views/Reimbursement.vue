<template>
  <div class="reimbursement-page reimbursement-container oa-page-container">
    <div class="oa-page-content">
      <el-tabs v-model="activeTab" class="reimbursement-tabs">
        <el-tab-pane label="报销申请" name="apply">
          <div class="tab-content reimbursement-tab-content">
            <!-- 驳回原因提示 -->
            <el-alert
              v-if="reimbursementForm.status === 'RETURNED' && reimbursementForm.comment"
              type="warning"
              :title="`驳回原因: ${reimbursementForm.comment}`"
              :closable="false"
              show-icon
              style="margin-bottom: 20px"
            />

            <!-- 本地草稿恢复提示 -->
            <div v-if="showDraftRestoreBanner" class="mobile-draft-banner" role="status">
              <span>检测到上次未提交的草稿，可一键恢复</span>
              <div class="mobile-draft-banner__actions">
                <el-button size="small" type="primary" @click="restoreLocalDraft">恢复草稿</el-button>
                <el-button size="small" @click="dismissLocalDraft">忽略</el-button>
              </div>
            </div>

            <!-- 表单区域 -->
            <el-form ref="reimbursementFormRef" :model="reimbursementForm" :rules="formRules" label-width="120px">
              <!-- 基本信息区域 -->
              <div class="form-section reimbursement-section oa-section-card">
                <div class="section-header oa-section-header">
                  <h3 class="oa-section-title">基本信息</h3>
                </div>
                <div class="form-content">
                  <el-row :gutter="20">
                    <el-col :xs="24" :sm="12" :span="12">
                      <el-form-item label="报销标题" prop="title">
                        <el-input v-model="reimbursementForm.title" placeholder="请输入报销标题" />
                      </el-form-item>
                    </el-col>
                    <el-col :xs="24" :sm="12" :span="12">
                      <el-form-item label="关联项目" prop="projectId">
                        <el-select
                          v-model="reimbursementForm.projectId"
                          placeholder="请选择关联项目"
                          clearable
                          style="width: 100%"
                        >
                          <el-option
                            v-for="project in projectList"
                            :key="project.id"
                            :label="project.name"
                            :value="project.id"
                          />
                        </el-select>
                      </el-form-item>
                    </el-col>
                  </el-row>
                  <el-row :gutter="20">
                    <el-col :xs="24" :sm="12" :span="12">
                      <el-form-item label="出差地点">
                        <el-input
                          v-model="reimbursementForm.destination"
                          placeholder="差旅报销请填写出差地点，如：北京"
                          clearable
                        />
                      </el-form-item>
                    </el-col>
                    <el-col :xs="24" :sm="12" :span="12">
                      <el-form-item label="出差时间段">
                        <OaDateRangePicker
                          v-model="tripRange"
                          type="daterange"
                          value-format="YYYY-MM-DD"
                          range-separator="至"
                          start-placeholder="开始日期"
                          end-placeholder="结束日期"
                          style="width: 100%"
                        />
                      </el-form-item>
                    </el-col>
                  </el-row>
                </div>
              </div>

              <!-- 费用明细区域 -->
              <div class="form-section reimbursement-section oa-section-card">
                <div class="section-header oa-section-header">
                  <h3 class="oa-section-title">费用明细</h3>
                </div>
                <div class="form-content">
                  <el-table
                    v-if="!isMobileViewport"
                    :data="reimbursementForm.items"
                    style="margin-bottom: 20px"
                    class="detail-table desktop-detail-table"
                  >
                    <el-table-column label="费用日期" width="160" align="left">
                      <template #default="{ row, $index }">
                        <el-form-item
                          :prop="'items.' + $index + '.expenseDate'"
                          :rules="{ required: true, message: '请选择日期', trigger: 'change' }"
                          class="table-form-item"
                        >
                          <el-date-picker
                            v-model="row.expenseDate"
                            type="date"
                            value-format="YYYY-MM-DD"
                            placeholder="选择日期"
                            style="width: 100%"
                          />
                        </el-form-item>
                      </template>
                    </el-table-column>
                    <el-table-column label="费用类别" width="140" align="left">
                      <template #default="{ row, $index }">
                        <el-form-item
                          :prop="'items.' + $index + '.itemCategory'"
                          :rules="{ required: true, message: '请选择类别', trigger: 'change' }"
                          class="table-form-item"
                        >
                          <el-select
                            v-model="row.itemCategory"
                            placeholder="选择类别"
                            style="width: 100%"
                            @change="onItemCategoryChange(row, $index)"
                          >
                            <el-option label="劳务费" value="劳务费" />
                            <el-option label="房屋费" value="房屋费" />
                            <el-option label="差旅费" value="差旅费" />
                            <el-option label="交通费" value="交通费" />
                            <el-option label="办公费" value="办公费" />
                            <el-option label="通信费" value="通信费" />
                            <el-option label="车辆费" value="车辆费" />
                            <el-option label="货运费" value="货运费" />
                            <el-option label="物料消耗费" value="物料消耗费" />
                            <el-option label="评审验收费" value="评审验收费" />
                            <el-option label="加班餐费" value="加班餐费" />
                            <el-option label="质保维护费(不含人工)" value="质保维护费(不含人工)" />
                            <el-option label="业务招待费" value="业务招待费" />
                            <el-option label="AI耗材费" value="AI耗材费" />
                          </el-select>
                        </el-form-item>
                      </template>
                    </el-table-column>
                    <el-table-column label="费用说明" align="left" min-width="280">
                      <template #default="{ row, $index }">
                        <el-input v-model="row.description" placeholder="费用说明" />
                      </template>
                    </el-table-column>
                    <el-table-column label="预算来源" width="200" align="left">
                      <template #default="{ row, $index }">
                        <el-select
                          v-model="row.budgetId"
                          placeholder="选择预算"
                          style="width: 100%"
                          clearable
                          @change="onBudgetChange(row, $index)"
                        >
                          <el-option
                            v-for="budget in availableBudgetsFiltered(row)"
                            :key="budget.id"
                            :label="`${budget.name} (余额: ¥${budget.remainingAmount})`"
                            :value="budget.id"
                          />
                        </el-select>
                      </template>
                    </el-table-column>
                    <el-table-column label="金额" width="140" align="left">
                      <template #default="{ row, $index }">
                        <el-form-item
                          :prop="'items.' + $index + '.amount'"
                          :rules="{ required: true, message: '请输入金额', trigger: 'blur' }"
                          class="table-form-item"
                        >
                          <el-input-number
                            v-model="row.amount"
                            :precision="2"
                            :min="0.01"
                            style="width: 100%"
                            @change="validateBudgetAmount(row)"
                          />
                        </el-form-item>
                      </template>
                    </el-table-column>
                    <el-table-column label="是否替票" width="110" align="left">
                      <template #default="{ row, $index }">
                        <el-form-item
                          :prop="'items.' + $index + '.hasReplacementTicket'"
                          :rules="{ required: true, message: '请选择是否替票', trigger: 'change' }"
                          class="table-form-item"
                        >
                          <el-select
                            v-model="row.hasReplacementTicket"
                            placeholder="选择"
                            style="width: 100%"
                            @change="onReplacementTicketChange(row)"
                          >
                            <el-option label="含" :value="true" />
                            <el-option label="不含" :value="false" />
                          </el-select>
                        </el-form-item>
                      </template>
                    </el-table-column>
                    <el-table-column label="备注" min-width="180" align="left">
                      <template #default="{ row, $index }">
                        <el-form-item
                          :prop="'items.' + $index + '.remark'"
                          :rules="
                            row.hasReplacementTicket ? { required: true, message: '请填写备注', trigger: 'blur' } : []
                          "
                          class="table-form-item"
                        >
                          <el-input v-model="row.remark" placeholder="替票说明" :disabled="!row.hasReplacementTicket" />
                        </el-form-item>
                      </template>
                    </el-table-column>
                    <el-table-column label="操作" width="80" align="left">
                      <template #default="{ $index }">
                        <el-button type="danger" circle @click="removeItem($index)">
                          <el-icon>
                            <Delete />
                          </el-icon>
                        </el-button>
                      </template>
                    </el-table-column>
                  </el-table>
                  <div v-if="isMobileViewport" class="mobile-reimbursement-items">
                    <article
                      v-for="(row, $index) in reimbursementForm.items"
                      :key="`mobile-item-${$index}`"
                      class="mobile-reimbursement-item"
                    >
                      <header>
                        <h4>费用明细 {{ $index + 1 }}</h4>
                        <el-button type="danger" text aria-label="删除此费用明细" @click="removeItem($index)">
                          删除
                        </el-button>
                      </header>
                      <el-form-item
                        :prop="'items.' + $index + '.expenseDate'"
                        :rules="{ required: true, message: '请选择日期', trigger: 'change' }"
                        label="费用日期"
                      >
                        <el-date-picker
                          v-model="row.expenseDate"
                          type="date"
                          value-format="YYYY-MM-DD"
                          placeholder="选择日期"
                        />
                      </el-form-item>
                      <el-form-item
                        :prop="'items.' + $index + '.itemCategory'"
                        :rules="{ required: true, message: '请选择类别', trigger: 'change' }"
                        label="费用类别"
                      >
                        <el-select
                          v-model="row.itemCategory"
                          placeholder="选择类别"
                          @change="onItemCategoryChange(row, $index)"
                        >
                          <el-option
                            v-for="category in expenseCategories"
                            :key="category"
                            :label="category"
                            :value="category"
                          />
                        </el-select>
                      </el-form-item>
                      <el-form-item label="费用说明"
                        ><el-input v-model="row.description" placeholder="费用说明"
                      /></el-form-item>
                      <el-form-item label="预算来源">
                        <el-select
                          v-model="row.budgetId"
                          placeholder="选择预算"
                          clearable
                          @change="onBudgetChange(row, $index)"
                        >
                          <el-option
                            v-for="budget in availableBudgetsFiltered(row)"
                            :key="budget.id"
                            :label="`${budget.name} (余额: ¥${budget.remainingAmount})`"
                            :value="budget.id"
                          />
                        </el-select>
                      </el-form-item>
                      <el-form-item
                        :prop="'items.' + $index + '.amount'"
                        :rules="{ required: true, message: '请输入金额', trigger: 'blur' }"
                        label="金额"
                      >
                        <el-input-number
                          v-model="row.amount"
                          :precision="2"
                          :min="0.01"
                          inputmode="decimal"
                          @change="validateBudgetAmount(row)"
                        />
                      </el-form-item>
                      <el-form-item
                        :prop="'items.' + $index + '.hasReplacementTicket'"
                        :rules="{ required: true, message: '请选择是否替票', trigger: 'change' }"
                        label="是否替票"
                      >
                        <el-select
                          v-model="row.hasReplacementTicket"
                          placeholder="选择"
                          @change="onReplacementTicketChange(row)"
                        >
                          <el-option label="含" :value="true" /><el-option label="不含" :value="false" />
                        </el-select>
                      </el-form-item>
                      <el-form-item
                        :prop="'items.' + $index + '.remark'"
                        :rules="
                          row.hasReplacementTicket ? { required: true, message: '请填写备注', trigger: 'blur' } : []
                        "
                        label="备注"
                      >
                        <el-input v-model="row.remark" placeholder="替票说明" :disabled="!row.hasReplacementTicket" />
                      </el-form-item>
                    </article>
                  </div>
                  <div class="table-actions">
                    <el-button type="primary" plain @click="addItem">
                      <el-icon>
                        <Plus />
                      </el-icon>
                      <span>添加明细</span>
                    </el-button>
                    <el-button plain @click="downloadImportTemplate">下载导入模板</el-button>
                    <el-upload
                      ref="excelImportUploadRef"
                      accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                      :auto-upload="false"
                      :show-file-list="false"
                      :limit="1"
                      :on-change="handleExcelFileChange"
                    >
                      <el-button type="success" plain>Excel 导入明细</el-button>
                    </el-upload>
                  </div>

                  <div style="margin-top: 20px">
                    <el-row :gutter="20">
                      <el-col :span="12">
                        <el-form-item label="总金额">
                          <el-input-number v-model="totalAmount" :precision="2" disabled style="width: 100%" />
                        </el-form-item>
                      </el-col>
                    </el-row>
                  </div>
                </div>
              </div>
            </el-form>

            <div class="form-section reimbursement-section oa-section-card">
              <div class="section-header oa-section-header">
                <h3 class="oa-section-title">凭证上传</h3>
              </div>
              <div class="form-content">
                <div class="oa-upload-panel">
                  <FileUpload
                    v-model="reimbursementForm.attachments"
                    :limit="20"
                    tip="支持图片、PDF、Word、Excel、ZIP/RAR 等格式，单个文件不超过 50MB，最多 20 个文件，尽量压缩包形式上传"
                    @success="handleFileUploadSuccess"
                    @remove="handleFileRemove"
                  />
                </div>
              </div>
            </div>

            <!-- 操作按钮区域 -->
            <div class="form-section reimbursement-section oa-section-card reimbursement-apply-actions">
              <div class="form-actions">
                <el-button size="large" v-throttle:2000="saveDraftReimbursement">保存草稿</el-button>
                <el-button type="primary" size="large" v-throttle:2000="submitReimbursement">提交审批</el-button>
                <el-button size="large" @click="resetForm">重置表单</el-button>
              </div>
            </div>

            <div v-if="activeTab === 'apply'" class="mobile-reimbursement-sticky-bar" role="region" aria-label="报销汇总与提交">
              <div class="mobile-reimbursement-sticky-bar__summary">
                <span class="mobile-reimbursement-sticky-bar__count">共 {{ reimbursementForm.items.length }} 项</span>
                <strong class="mobile-reimbursement-sticky-bar__amount">合计 {{ formatMoney(totalAmount) }}</strong>
              </div>
              <div class="mobile-reimbursement-sticky-bar__actions">
                <el-button v-throttle:2000="saveDraftReimbursement">保存草稿</el-button>
                <el-button type="primary" v-throttle:2000="submitReimbursement">提交审批</el-button>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="报销列表" name="list">
          <div class="tab-content reimbursement-tab-content">
            <!-- 查询操作区域 -->
            <div class="operation-section reimbursement-section">
              <div class="filter-container reimbursement-filter oa-filter-card">
                <el-row class="reimbursement-filter-row" :gutter="16" align="middle">
                  <el-col class="reimbursement-filter-field" :xs="24" :sm="12" :md="4" :span="4">
                    <el-select
                      v-model="listFilters.status"
                      aria-label="报销状态"
                      placeholder="选择状态"
                      clearable
                      style="width: 100%"
                      @change="fetchReimbursementList"
                    >
                      <el-option label="全部状态" :value="null" />
                      <el-option
                        v-for="status in statusOptions"
                        :key="status.value"
                        :label="status.label"
                        :value="status.value"
                      />
                    </el-select>
                  </el-col>
                  <el-col class="reimbursement-filter-field" :xs="24" :sm="24" :md="8" :span="8">
                    <el-date-picker
                      v-model="listFilters.dateRange"
                      aria-label="报销申请日期范围"
                      type="daterange"
                      range-separator="至"
                      start-placeholder="开始日期"
                      end-placeholder="结束日期"
                      format="YYYY-MM-DD"
                      value-format="YYYY-MM-DD"
                      clearable
                      style="width: 100%"
                      @change="onDateRangeChange"
                    />
                  </el-col>
                  <el-col class="reimbursement-filter-field" :xs="24" :sm="12" :md="6" :span="6">
                    <el-input
                      v-model="listFilters.keyword"
                      aria-label="报销标题关键字"
                      placeholder="搜索标题关键字"
                      clearable
                      style="width: 100%"
                      @clear="fetchReimbursementList"
                      @keyup.enter="fetchReimbursementList"
                    />
                  </el-col>
                  <el-col :xs="24" :sm="12" :md="6" :span="6" class="reimbursement-filter-actions">
                    <el-button @click="resetFilters">重置</el-button>
                    <el-button type="primary" @click="fetchReimbursementList">查询</el-button>
                  </el-col>
                </el-row>
              </div>
            </div>

            <div class="table-section reimbursement-section oa-section-card">
              <div class="section-header oa-section-header">
                <h3 class="oa-section-title">报销记录</h3>
              </div>
              <BaseTable
                v-if="!isMobileViewport"
                class="reimbursement-table desktop-reimbursement-list"
                :data="reimbursementList"
                :total="approvalPagination.total"
                :loading="listLoading"
                :key="(row) => row.id"
                :columns="columns"
                :current-page="approvalPagination.currentPage"
                :page-size="approvalPagination.pageSize"
                @page-change="handleApprovalCurrentChange"
                @size-change="handleApprovalSizeChange"
              >
                <template #status="scope">
                  <el-tag :type="getReimbursementStatusTagType(scope.row.status)">
                    {{ formatReimbursementStatus(scope.row.status) }}
                  </el-tag>
                </template>
                <template #createTime="scope">
                  {{ formatDate(scope.row.createTime, 'datetime') }}
                </template>
                <template #actions="scope">
                  <el-button size="small" @click="openDetail(scope.row)">查看详情</el-button>
                  <el-button
                    size="small"
                    type="primary"
                    :disabled="scope.row.status !== 'DRAFT' && scope.row.status !== 'RETURNED'"
                    @click="editReimbursement(scope.row)"
                  >
                    编辑
                  </el-button>
                  <el-button
                    v-if="scope.row.status === 'DRAFT' || scope.row.status === 'RETURNED'"
                    size="small"
                    type="success"
                    @click="submitReimbursementForApproval(scope.row)"
                  >
                    {{ scope.row.status === 'RETURNED' ? '重新提交' : '提交审批' }}
                  </el-button>
                  <el-button
                    v-if="scope.row.status === 'REJECTED'"
                    size="small"
                    type="primary"
                    plain
                    @click="copyReimbursement(scope.row)"
                  >
                    复制
                  </el-button>
                  <el-button
                    size="small"
                    type="danger"
                    :disabled="scope.row.status !== 'DRAFT' && scope.row.status !== 'RETURNED'"
                    @click="deleteReimbursement(scope.row)"
                  >
                    删除
                  </el-button>
                </template>
              </BaseTable>
              <section v-if="isMobileViewport" class="mobile-reimbursement-list" :aria-busy="listLoading">
                <article v-for="row in reimbursementList" :key="row.id" class="mobile-reimbursement-record">
                  <header>
                    <div>
                      <h4>{{ row.title || '未命名报销' }}</h4>
                      <p>{{ formatDate(row.createTime, 'datetime') }}</p>
                    </div>
                    <el-tag :type="getReimbursementStatusTagType(row.status)">{{
                      formatReimbursementStatus(row.status)
                    }}</el-tag>
                  </header>
                  <dl>
                    <dt>关联项目</dt>
                    <dd>{{ row.projectName || '无关联项目' }}</dd>
                    <dt>报销金额</dt>
                    <dd class="mobile-reimbursement-record__amount">{{ formatMoney(row.totalAmount) }}</dd>
                  </dl>
                  <footer>
                    <el-button size="small" @click="openDetail(row)">查看详情</el-button>
                    <el-button
                      size="small"
                      type="primary"
                      :disabled="row.status !== 'DRAFT' && row.status !== 'RETURNED'"
                      @click="editReimbursement(row)"
                      >编辑</el-button
                    >
                    <el-button
                      v-if="row.status === 'DRAFT' || row.status === 'RETURNED'"
                      size="small"
                      type="success"
                      @click="submitReimbursementForApproval(row)"
                      >{{ row.status === 'RETURNED' ? '重新提交' : '提交审批' }}</el-button
                    >
                    <el-button
                      v-if="row.status === 'REJECTED'"
                      size="small"
                      type="primary"
                      plain
                      @click="copyReimbursement(row)"
                      >复制</el-button
                    >
                    <el-button
                      size="small"
                      type="danger"
                      :disabled="row.status !== 'DRAFT' && row.status !== 'RETURNED'"
                      @click="deleteReimbursement(row)"
                      >删除</el-button
                    >
                  </footer>
                </article>
                <el-empty v-if="!listLoading && reimbursementList.length === 0" description="暂无报销记录" />
                <el-pagination
                  v-if="approvalPagination.total > 0"
                  :current-page="approvalPagination.currentPage"
                  :page-size="approvalPagination.pageSize"
                  :total="approvalPagination.total"
                  layout="prev, pager, next"
                  small
                  background
                  @current-change="handleApprovalCurrentChange"
                />
              </section>
              <!-- <el-table v-loading="listLoading" :data="reimbursementList" style="width: 100%">
              <el-table-column prop="title" label="报销标题" show-overflow-tooltip align="left" />
              <el-table-column label="关联项目" show-overflow-tooltip align="left">
                <template #default="scope">
                  {{ scope.row.project?.name || '无关联项目' }}
                </template>
              </el-table-column>
              <el-table-column label="出差信息" width="200" align="left">
                <template #default="scope">
                  <template v-if="scope.row.destination || scope.row.tripStart">
                    <div v-if="scope.row.destination">{{ scope.row.destination }}</div>
                    <div v-if="scope.row.tripStart" class="trip-time">
                      {{ scope.row.tripStart }} 至 {{ scope.row.tripEnd || scope.row.tripStart }}
                    </div>
                  </template>
                  <span v-else>-</span>
                </template>
              </el-table-column>
              <el-table-column prop="totalAmount" label="总金额" width="120" align="left">
                <template #default="scope">
                  {{ formatMoney(scope.row.totalAmount) }}
                </template>
              </el-table-column>
              <el-table-column prop="status" label="状态" width="150" align="left">
                <template #default="scope">
                  <el-tag :type="getReimbursementStatusTagType(scope.row.status)">
                    {{ formatReimbursementStatus(scope.row.status) }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="createTime" label="申请时间" width="180" align="left">
                <template #default="scope">
                  {{ formatDate(scope.row.createTime, 'datetime') }}
                </template>
              </el-table-column>
              <el-table-column label="操作" width="320" align="left" fixed="right">
                <template #default="scope">
                  <el-button size="small" @click="openDetail(scope.row)">查看详情</el-button>
                  <el-button
                    size="small"
                    type="primary"
                    :disabled="scope.row.status !== 'DRAFT'"
                    @click="editReimbursement(scope.row)"
                  >
                    编辑
                  </el-button>
                  <el-button
                    v-if="scope.row.status === 'DRAFT'"
                    size="small"
                    type="success"
                    @click="submitReimbursementForApproval(scope.row)"
                  >
                    提交审批
                  </el-button>
                  <el-button
                    size="small"
                    type="danger"
                    :disabled="scope.row.status !== 'DRAFT'"
                    @click="deleteReimbursement(scope.row)"
                  >
                    删除
                  </el-button>
                </template>
              </el-table-column>
            </el-table> -->
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="统计报表" name="statistics">
          <div class="tab-content reimbursement-tab-content">
            <div class="statistics-section reimbursement-section oa-section-card">
              <div class="section-header oa-section-header">
                <h3 class="oa-section-title">统计查询</h3>
              </div>
              <el-date-picker
                v-model="statisticsDateRange"
                type="monthrange"
                range-separator="至"
                start-placeholder="开始月份"
                end-placeholder="结束月份"
                format="YYYY-MM"
                value-format="YYYY-MM"
                @change="fetchStatisticsData"
              />
              <el-button type="primary" style="margin-left: 10px" @click="fetchStatisticsData">查询</el-button>
            </div>

            <div class="summary-section reimbursement-section oa-section-card">
              <div class="section-header oa-section-header">
                <h3 class="oa-section-title">数据汇总</h3>
              </div>
              <div class="summary-cards">
                <el-card class="summary-card">
                  <div class="card-content">
                    <div class="card-title">报销总额</div>
                    <div class="card-value">{{ formatMoney(statisticsSummary.totalAmount || 0) }}</div>
                  </div>
                </el-card>
                <el-card class="summary-card">
                  <div class="card-content">
                    <div class="card-title">报销次数</div>
                    <div class="card-value">{{ statisticsSummary.totalCount || 0 }}</div>
                  </div>
                </el-card>
                <el-card class="summary-card">
                  <div class="card-content">
                    <div class="card-title">通过率</div>
                    <div class="card-value">{{ statisticsSummary.approvalRate || '0%' }}</div>
                  </div>
                </el-card>
                <el-card class="summary-card">
                  <div class="card-content">
                    <div class="card-title">最常类别</div>
                    <div class="card-value">{{ statisticsSummary.mostUsedCategory || '-' }}</div>
                  </div>
                </el-card>
                <el-card class="summary-card">
                  <div class="card-content">
                    <div class="card-title">平均金额</div>
                    <div class="card-value">{{ formatMoney(statisticsSummary.avgAmount || 0) }}</div>
                  </div>
                </el-card>
              </div>
            </div>

            <div class="table-section reimbursement-section oa-section-card">
              <div class="section-header oa-section-header">
                <h3 class="oa-section-title">明细统计</h3>
              </div>
              <BaseTable :data="statisticsData" :columns="statisticsColumns" :show-pagination="false" />
            </div>

            <div class="chart-section reimbursement-section oa-section-card">
              <div class="section-header oa-section-header">
                <h3 class="oa-section-title">图表分析</h3>
              </div>
              <div class="chart-container">
                <el-empty v-if="!statisticsData.length" description="暂无数据" />
                <div v-else>
                  <div id="reimbursementStatisticsChart" style="width: 100%; height: 400px"></div>
                </div>
              </div>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>

      <!-- Form Dialog -->
      <el-dialog v-model="formDialogVisible" :title="isEdit ? '编辑报销申请' : '新建报销申请'" width="60%">
        <el-form :model="formData" label-width="120px">
          <el-form-item label="报销标题" prop="title">
            <el-input v-model="formData.title"></el-input>
          </el-form-item>

          <el-form-item label="出差地点">
            <el-input v-model="formData.destination" placeholder="差旅报销请填写出差地点，如：北京" clearable></el-input>
          </el-form-item>

          <el-form-item label="出差时间段">
            <el-date-picker
              v-model="formData.tripRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              style="width: 100%"
            />
          </el-form-item>

          <el-form-item label="关联项目" prop="projectId">
            <el-select v-model="formData.projectId" placeholder="请选择关联项目" clearable style="width: 100%">
              <el-option v-for="project in projectList" :key="project.id" :label="project.name" :value="project.id" />
            </el-select>
          </el-form-item>

          <el-divider>费用明细</el-divider>
          <el-table :data="formData.items" size="small">
            <el-table-column label="费用日期">
              <template #default="{ row }">
                <el-date-picker v-model="row.expenseDate" type="date" value-format="YYYY-MM-DD"></el-date-picker>
              </template>
            </el-table-column>
            <el-table-column label="费用类别">
              <template #default="{ row }">
                <el-input v-model="row.itemCategory"></el-input>
              </template>
            </el-table-column>
            <el-table-column label="描述">
              <template #default="{ row }">
                <el-input v-model="row.description"></el-input>
              </template>
            </el-table-column>
            <el-table-column label="金额">
              <template #default="{ row }">
                <el-input-number v-model="row.amount" :precision="2"></el-input-number>
              </template>
            </el-table-column>
            <el-table-column label="是否替票" width="120">
              <template #default="{ row }">
                <el-select v-model="row.hasReplacementTicket" placeholder="选择">
                  <el-option label="含" :value="true" />
                  <el-option label="不含" :value="false" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="备注" min-width="180">
              <template #default="{ row }">
                <el-input v-model="row.remark" placeholder="替票说明" :disabled="!row.hasReplacementTicket" />
              </template>
            </el-table-column>
            <el-table-column label="操作">
              <template #default="{ $index }">
                <el-button type="danger" size="small" @click="removeItemForDialog($index)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-button style="margin-top: 10px" @click="addItemForDialog">添加明细</el-button>

          <el-divider>凭证上传</el-divider>
          <FileUpload
            v-model="formData.attachments"
            :limit="20"
            tip="支持图片、PDF、Word、Excel、ZIP/RAR 等格式，单个文件不超过 50MB，最多 20 个文件，尽量压缩包形式上传"
            @success="handleFileUploadSuccess"
            @remove="handleFileRemove"
          />
        </el-form>
        <template #footer>
          <el-button @click="formDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleSubmit">提交</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="importDialogVisible" title="确认导入报销明细" width="760px" destroy-on-close>
        <el-alert
          :title="`已识别 ${excelImportRows.length} 条有效明细，将追加到当前表单。`"
          type="success"
          :closable="false"
          show-icon
        />
        <el-table :data="excelImportRows.slice(0, 20)" max-height="360" size="small" style="margin-top: 16px">
          <el-table-column prop="expenseDate" label="费用日期" width="120" />
          <el-table-column prop="itemCategory" label="费用类别" width="130" />
          <el-table-column prop="description" label="费用说明" min-width="220" show-overflow-tooltip />
          <el-table-column prop="amount" label="金额" width="110" />
          <el-table-column label="是否替票" width="100">
            <template #default="{ row }">{{ row.hasReplacementTicket ? '含' : '不含' }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        </el-table>
        <div v-if="excelImportRows.length > 20" class="import-preview-tip">
          仅预览前 20 条，共 {{ excelImportRows.length }} 条。
        </div>
        <template #footer>
          <el-button @click="cancelExcelImport">取消</el-button>
          <el-button type="primary" @click="confirmExcelImport">确认追加</el-button>
        </template>
      </el-dialog>

      <!-- 详情对话框 -->
      <ReimbursementDetail
        v-if="detailDialogVisible"
        :visible="detailDialogVisible"
        :reimbursement="currentReimbursement"
        @close="closeDetail"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, computed, reactive, watch, defineAsyncComponent } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import api from '../utils/axios.js'
import { Plus, Search, Delete } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { APP_CONFIG } from '../utils/config.js'
import { formatMoney, formatDate, formatReimbursementStatus, getReimbursementStatusTagType } from '../utils/format.js'
import { FileUpload, BaseTable, OaDateRangePicker } from '../components'
import { getReimbursementImportCellValue } from '@/utils/reimbursementImport'
import { useLocalDraft } from '@/composables/useLocalDraft'
import { initEchartsInstance } from '@/utils/echartsLoader'
import { loadXlsx } from '@/utils/documentPreview'

// 桌面/移动两套视图只挂载当前端的那一套。
// 此前靠 CSS display:none 切换,另一套仍然完整渲染:
// 一页 100 条时桌面会额外挂载 100 张移动卡片(每张 5 个按钮 + 标签),
// 移动端也会挂载整张桌面表格,双倍组件量直接把页面拖卡。
const mobileMediaQuery =
  typeof window !== 'undefined' && typeof window.matchMedia === 'function'
    ? window.matchMedia('(max-width: 768px)')
    : null
const isMobileViewport = ref(mobileMediaQuery?.matches ?? false)
mobileMediaQuery?.addEventListener('change', (event) => {
  isMobileViewport.value = event.matches
})

const columns = [
  {
    prop: 'title',
    label: '报销标题'
  },
  {
    prop: 'projectName',
    label: '关联项目',
    formatter: (row) => {
      return row.projectName || '无关联项目'
    }
  },
  {
    prop: 'totalAmount',
    label: '总金额'
  },
  {
    prop: 'status',
    label: '状态',
    slot: 'status'
  },
  {
    prop: 'createTime',
    label: '申请时间',
    slot: 'createTime'
  },
  {
    prop: 'actions',
    label: '操作',
    slot: 'actions',
    width: 320,
    fixed: 'right'
  }
]
const userStore = useUserStore()
const router = useRouter()
const currentUser = computed(() => userStore.user)

// 详情对话框相关状态
const detailDialogVisible = ref(false)
const currentReimbursement = ref(null)
const approvalPagination = reactive({
  currentPage: 1,
  pageSize: 10, // 增加默认分页大小，显示更多记录
  total: 0
})

// 懒加载组件
const ReimbursementDetail = defineAsyncComponent(() => import('./ReimbursementDetail.vue'))

// 打开详情
// 列表接口已改为轻量 DTO（不含 items/attachments），详情数据统一按 id 拉取完整实体
const openDetail = async (row) => {
  try {
    detailDialogVisible.value = true
    const response = await api.get(`/api/oa/reimbursement/${row.id}`)
    currentReimbursement.value = response.data.data || response.data
  } catch (error) {
    console.error('获取报销详情失败:', error)
    ElMessage.error('获取报销详情失败')
    detailDialogVisible.value = false
  }
}

// 关闭详情
const closeDetail = () => {
  detailDialogVisible.value = false
  currentReimbursement.value = null
}

// Tab控制
const activeTab = ref('apply')

// 报销申请表单
const reimbursementForm = reactive({
  id: null,
  title: '',
  projectId: null,
  destination: '',
  tripStart: null,
  tripEnd: null,
  items: [],
  attachments: [],
  status: null,
  comment: null
})

// 出差时间段（daterange 与 tripStart/tripEnd 的双向映射）
const tripRange = computed({
  get: () =>
    reimbursementForm.tripStart && reimbursementForm.tripEnd
      ? [reimbursementForm.tripStart, reimbursementForm.tripEnd]
      : null,
  set: (val) => {
    reimbursementForm.tripStart = val?.[0] || null
    reimbursementForm.tripEnd = val?.[1] || null
  }
})

// 表单验证规则
const formRules = {
  title: [
    { required: true, message: '请输入报销标题', trigger: 'blur' },
    { min: 2, max: 100, message: '报销标题长度在2到100个字符', trigger: 'blur' }
  ],
  projectId: [{ required: true, message: '请选择关联项目', trigger: 'change' }]
}

const reimbursementFormRef = ref(null)
const reimbursementList = ref([])
const projectList = ref([])
const statisticsData = ref([])
const statisticsSummary = ref({})
const statisticsDateRange = ref([])
const availableBudgets = ref([])
const budgetItems = ref([])
const importDialogVisible = ref(false)
const excelImportRows = ref([])
const excelImportUploadRef = ref(null)

const IMPORT_TEMPLATE_URL = '/templates/reimbursement-detail-import-template.xlsx'
const MAX_IMPORT_ROWS = 500
const CATEGORY_ALIASES = {
  房屋费用: '房屋费',
  '差旅费(含住宿费、差旅打车费)': '差旅费',
  '交通费(市内交通费)': '交通费',
  '办公费(含打印费)': '办公费',
  评审验收费用: '评审验收费',
  '质保维护费用(不含人工)': '质保维护费(不含人工)',
  AI耗材: 'AI耗材费'
}
const VALID_CATEGORIES = new Set([
  '劳务费',
  '房屋费',
  '差旅费',
  '交通费',
  '办公费',
  '通信费',
  '车辆费',
  '货运费',
  '物料消耗费',
  '评审验收费',
  '加班餐费',
  '质保维护费(不含人工)',
  '业务招待费',
  'AI耗材费'
])
const expenseCategories = [...VALID_CATEGORIES]
const HEADER_ALIASES = {
  expenseDate: ['费用日期', '报销日期', '发生日期', '日期'],
  itemCategory: ['费用类别', '类别', '报销类别'],
  description: ['费用说明', '费用描述', '说明', '描述'],
  amount: ['金额', '报销金额', '报销金额(元)', '金额(元)'],
  hasReplacementTicket: ['是否替票', '是否含替票', '替票'],
  remark: ['备注', '备注说明', '替票说明']
}

// 筛选相关变量
const listFilters = reactive({
  status: null,
  dateRange: null,
  keyword: ''
})
const listLoading = ref(false)
const statusOptions = ref([])

const statisticsColumns = [
  { prop: 'category', label: '费用类别' },
  { prop: 'totalAmount', label: '总金额' },
  { prop: 'count', label: '次数' },
  { prop: 'avgAmount', label: '平均金额' }
]

// 计算总金额
const totalAmount = computed(() => {
  return reimbursementForm.items.reduce((sum, item) => sum + (item.amount || 0), 0)
})

// 原有的弹窗相关变量
const formDialogVisible = ref(false)
const isEdit = ref(false)

const initialFormData = () => ({
  id: null,
  title: '',
  projectId: null,
  destination: '',
  tripRange: null,
  items: [],
  attachments: []
})
const formData = ref(initialFormData())

// Fetch data - 使用统一的API调用
const fetchProjects = async () => {
  if (!currentUser.value || !currentUser.value.id) {
    console.log('用户信息不存在，跳过项目列表加载')
    projectList.value = [] // 设置为空数组
    return
  }
  try {
    const response = await api.get(`/api/projects/user/${currentUser.value.id}`)
    // API 返回格式: { code: 200, message: "操作成功", data: [...] }
    // 终态项目不可报销，直接过滤掉
    projectList.value = (response.data.data || response.data || []).filter(
      (project) => !['CLOSED', 'COMPLETED'].includes(project.status)
    )
  } catch (error) {
    console.error('获取项目列表失败:', error)
    // 不显示错误消息，因为项目列表不是必需的
    projectList.value = [] // Ensure it's an empty array on error
  }
}

// 获取可用预算（报销场景专用接口，允许项目成员访问）
const fetchAvailableBudgets = async (projectId) => {
  if (!projectId) {
    availableBudgets.value = []
    budgetItems.value = []
    return
  }

  try {
    // 使用报销场景专用接口，允许项目成员访问预算信息
    const response = await api.get(`/api/budgets/project/${projectId}/reimbursement-budgets`)
    availableBudgets.value = response.data.data || response.data || []

    // 获取预算明细
    const itemsResponse = await api.get(`/api/budgets/project/${projectId}/reimbursement-budget-items`)
    budgetItems.value = itemsResponse.data.data || itemsResponse.data || []
  } catch (error) {
    console.error('获取预算信息失败:', error)
    availableBudgets.value = []
    budgetItems.value = []
  }
}

// 编辑模式标志，用于防止watch在编辑时清空预算选择
let isEditingMode = false

// 监听项目变化
watch(
  () => reimbursementForm.projectId,
  (newProjectId, oldProjectId) => {
    // 编辑模式下不处理，避免重复加载和数据竞争
    if (isEditingMode) {
      return
    }

    if (newProjectId) {
      fetchAvailableBudgets(newProjectId)
    } else {
      availableBudgets.value = []
      budgetItems.value = []
      // 清空所有明细项的预算选择
      reimbursementForm.items.forEach((item) => {
        item.budgetId = null
        item.budgetItemId = null
      })
    }
  }
)

const localDraft = useLocalDraft(() => `reimbursement-draft-${userStore.user?.id || 'guest'}`)
const showDraftRestoreBanner = ref(false)
let draftSaveTimer = null
let suppressDraftAutoSave = false

const hasSubstantiveDraft = () =>
  Boolean(
    reimbursementForm.title?.trim() ||
      reimbursementForm.projectId ||
      reimbursementForm.destination?.trim() ||
      reimbursementForm.tripStart ||
      reimbursementForm.tripEnd ||
      reimbursementForm.items.length > 0 ||
      reimbursementForm.attachments.length > 0
  )

const scheduleLocalDraftSave = () => {
  if (suppressDraftAutoSave || reimbursementForm.id) return
  if (draftSaveTimer) clearTimeout(draftSaveTimer)
  draftSaveTimer = setTimeout(() => {
    draftSaveTimer = null
    if (!reimbursementForm.id && hasSubstantiveDraft()) {
      localDraft.saveDraft(JSON.parse(JSON.stringify(reimbursementForm)))
    }
  }, 500)
}

const clearLocalDraft = () => {
  if (draftSaveTimer) {
    clearTimeout(draftSaveTimer)
    draftSaveTimer = null
  }
  localDraft.clearDraft()
  showDraftRestoreBanner.value = false
}

const restoreLocalDraft = () => {
  const payload = localDraft.loadDraft()
  if (!payload) {
    showDraftRestoreBanner.value = false
    return
  }
  suppressDraftAutoSave = true
  Object.assign(reimbursementForm, {
    id: null,
    title: payload.title || '',
    projectId: payload.projectId ?? null,
    destination: payload.destination || '',
    tripStart: payload.tripStart || null,
    tripEnd: payload.tripEnd || null,
    items: Array.isArray(payload.items) ? payload.items : [],
    attachments: Array.isArray(payload.attachments) ? payload.attachments : [],
    status: null,
    comment: null
  })
  showDraftRestoreBanner.value = false
  setTimeout(() => {
    suppressDraftAutoSave = false
  }, 0)
  ElMessage.success('已恢复上次未提交的草稿')
}

const dismissLocalDraft = () => {
  clearLocalDraft()
}

watch(reimbursementForm, scheduleLocalDraftSave, { deep: true })

onMounted(async () => {
  // 首先尝试获取用户信息，但不阻塞其他功能
  if (!userStore.user) {
    try {
      await userStore.fetchUser()
    } catch (error) {
      console.error('获取用户信息失败:', error)
      // 不显示错误消息，因为路由守卫已经处理了认证
    }
  }

  // 初始化状态选项
  initializeStatusOptions()

  // 检测是否存在本地未提交草稿
  if (!reimbursementForm.id && localDraft.refreshDraftStatus()) {
    showDraftRestoreBanner.value = true
  }

  // 继续加载其他数据
  fetchReimbursementList()
  fetchProjects()

  // 从全局配置获取默认月份范围
  if (APP_CONFIG && APP_CONFIG.DEFAULT_DATE_RANGE) {
    statisticsDateRange.value = APP_CONFIG.DEFAULT_DATE_RANGE.getMonthRange()
  }
  fetchStatisticsData()
})

// Form Dialog Logic
const openFormDialog = (row) => {
  isEdit.value = !!row
  if (row) {
    formData.value = JSON.parse(JSON.stringify(row))
    // Ensure projectId is set, default to null if not present in row
    formData.value.projectId = row.projectId || null
    // 出差时间段：由 tripStart/tripEnd 组合为 daterange
    formData.value.tripRange =
      row.tripStart && row.tripEnd
        ? [row.tripStart, row.tripEnd]
        : row.tripStart
          ? [row.tripStart, row.tripStart]
          : null
    // 确保附件格式统一
    formData.value.attachments = (formData.value.attachments || []).map((att) => {
      // 兼容新旧格式
      if (typeof att === 'string') {
        return { url: att, originalName: att.substring(att.lastIndexOf('/') + 1) }
      } else {
        return { url: att.url, originalName: att.originalName || att.url.substring(att.url.lastIndexOf('/') + 1) }
      }
    })
  } else {
    formData.value = initialFormData()
  }
  formDialogVisible.value = true
}

// 原有的弹窗相关函数（保留用于弹窗）
const addItemForDialog = () => {
  formData.value.items.push({
    expenseDate: '',
    itemCategory: '',
    description: '',
    amount: 0,
    hasReplacementTicket: false,
    remark: ''
  })
}

const removeItemForDialog = (index) => {
  formData.value.items.splice(index, 1)
}

const handleSubmit = async () => {
  try {
    // 将弹窗里的 daterange 拆回 tripStart/tripEnd 提交
    const { tripRange, ...rest } = formData.value
    const payload = {
      ...rest,
      destination: rest.destination || null,
      tripStart: tripRange?.[0] || null,
      tripEnd: tripRange?.[1] || null
    }
    if (isEdit.value) {
      await api.put(`/api/oa/reimbursement/${formData.value.id}`, payload)
      ElMessage.success('更新成功')
    } else {
      await api.post('/api/oa/reimbursement', payload)
      ElMessage.success('创建成功')
    }
    formDialogVisible.value = false
    fetchReimbursementList()
  } catch (error) {
    console.error('操作失败:', error)
    ElMessage.error('操作失败: ' + (error.response?.data?.message || error.message))
  }
}

const handleDelete = (id) => {
  ElMessageBox.confirm('确定要删除吗?', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    try {
      await api.delete(`/api/oa/reimbursement/${id}`)
      ElMessage.success('删除成功')
      fetchReimbursementList()
    } catch (error) {
      console.error('删除失败:', error)
      ElMessage.error('删除失败: ' + (error.response?.data?.message || error.message))
    }
  })
}

// 状态和格式化函数现在从统一的格式化工具导入

// 初始化状态选项
const initializeStatusOptions = () => {
  statusOptions.value = [
    { label: '草稿', value: 'DRAFT' },
    { label: '待项目经理审批', value: 'PENDING_MANAGER_APPROVAL' },
    { label: '待领导审批', value: 'PENDING_LEADER_APPROVAL' },
    { label: '待财务审查', value: 'PENDING_FINANCE_REVIEW' },
    { label: '已通过', value: 'APPROVED' },
    { label: '已驳回待修改', value: 'RETURNED' },
    { label: '已拒绝', value: 'REJECTED' }
  ]
}

// 日期范围变化处理
const onDateRangeChange = (dateRange) => {
  listFilters.dateRange = dateRange
  fetchReimbursementList()
}

// 筛选功能的列表获取函数
const fetchReimbursementList = async () => {
  listLoading.value = true
  try {
    const params = {}
    // 添加分页参数
    params.page = approvalPagination.currentPage - 1 // 后端从0开始计数
    params.size = approvalPagination.pageSize
    // 添加筛选参数
    if (listFilters.status) {
      params.status = listFilters.status
    }
    if (listFilters.dateRange && listFilters.dateRange.length === 2) {
      params.startDate = listFilters.dateRange[0]
      params.endDate = listFilters.dateRange[1]
    }
    if (listFilters.keyword && listFilters.keyword.trim()) {
      params.keyword = listFilters.keyword.trim()
    }

    const response = await api.get('/api/oa/reimbursement', { params })
    // 处理返回的数据
    if (Array.isArray(response.data.data)) {
      // 如果返回的是数组，则直接使用
      reimbursementList.value = response.data.data
      approvalPagination.total = response.data.data.length // 注意：这里只是临时处理，实际应该由后端返回总数
    } else if (response.data.data && response.data.data.content) {
      // 如果返回的是分页对象，则提取content属性
      reimbursementList.value = response.data.data.content
      approvalPagination.total = response.data.data.totalElements || 0
    } else {
      reimbursementList.value = []
      approvalPagination.total = 0
    }
  } catch (error) {
    console.error('获取报销列表失败:', error)
    ElMessage.error('获取报销列表失败: ' + (error.response?.data?.message || error.message))
  } finally {
    listLoading.value = false
  }
}

// 重置筛选条件
const resetFilters = () => {
  Object.assign(listFilters, {
    status: null,
    dateRange: null,
    keyword: ''
  })
  fetchReimbursementList()
}

const fetchStatisticsData = async () => {
  if (!statisticsDateRange.value || statisticsDateRange.value.length !== 2) {
    return
  }

  try {
    // 将月份范围转换为日期范围
    let startMonth = statisticsDateRange.value[0] // 可能是 Date 对象或字符串
    let endMonth = statisticsDateRange.value[1] // 可能是 Date 对象或字符串

    // 确保转换为 YYYY-MM 格式的字符串
    if (startMonth instanceof Date) {
      startMonth = startMonth.getFullYear() + '-' + String(startMonth.getMonth() + 1).padStart(2, '0')
    }
    if (endMonth instanceof Date) {
      endMonth = endMonth.getFullYear() + '-' + String(endMonth.getMonth() + 1).padStart(2, '0')
    }

    // 开始日期: 月份的第一天
    const startDate = `${startMonth}-01`

    // 结束日期: 月份的最后一天
    const [endYear, endMonthNum] = endMonth.split('-')
    const endDate = new Date(parseInt(endYear), parseInt(endMonthNum), 0).getDate()
    const endDateString = `${endMonth}-${String(endDate).padStart(2, '0')}`

    const response = await api.get('/api/oa/reimbursement/statistics', {
      params: {
        startDate: startDate,
        endDate: endDateString
      }
    })
    // API 返回格式: { code: 200, message: "操作成功", data: { details: [...], summary: {...} } }
    const statisticsResponse = response.data.data || response.data
    statisticsData.value = statisticsResponse.details || []
    statisticsSummary.value = statisticsResponse.summary || {}
    renderChart()
  } catch (error) {
    console.error('获取统计数据失败:', error)
    console.error('错误响应:', error.response)
    // 显示详细错误以便调试
    ElMessage.error('获取统计数据失败: ' + (error.response?.data?.message || error.message))
    statisticsData.value = []
    statisticsSummary.value = {}
  }
}

let reimbursementChartInstance = null

const renderChart = async () => {
  const chartDom = document.getElementById('reimbursementStatisticsChart')
  if (!chartDom) return

  reimbursementChartInstance = await initEchartsInstance(chartDom)
  if (!reimbursementChartInstance) return
  const option = {
    tooltip: {
      trigger: 'item'
    },
    legend: {
      orient: 'vertical',
      left: 'left'
    },
    series: [
      {
        name: '报销费用分布',
        type: 'pie',
        radius: '50%',
        data: statisticsData.value.map((item) => ({
          value: item.totalAmount,
          name: item.category
        })),
        emphasis: {
          itemStyle: {
            shadowBlur: 10,
            shadowOffsetX: 0,
            shadowColor: 'rgba(0, 0, 0, 0.5)'
          }
        }
      }
    ]
  }

  reimbursementChartInstance.setOption(option, true)
}

onBeforeUnmount(() => {
  if (draftSaveTimer) {
    clearTimeout(draftSaveTimer)
    draftSaveTimer = null
  }
  reimbursementChartInstance?.dispose()
  reimbursementChartInstance = null
})

// 保存草稿
const saveDraftReimbursement = async () => {
  // 表单验证
  if (!reimbursementFormRef.value) return false

  try {
    await reimbursementFormRef.value.validate()

    // 检查是否有费用明细
    if (!reimbursementForm.items.length) {
      ElMessage.error('请至少添加一项费用明细')
      return false
    }

    // 准备提交数据
    const submitData = {
      title: reimbursementForm.title,
      projectId: reimbursementForm.projectId,
      destination: reimbursementForm.destination || null,
      tripStart: reimbursementForm.tripStart || null,
      tripEnd: reimbursementForm.tripEnd || null,
      items: reimbursementForm.items,
      attachments: reimbursementForm.attachments
    }

    let response
    if (reimbursementForm.id) {
      // 更新草稿
      response = await api.put(`/api/oa/reimbursement/${reimbursementForm.id}`, submitData)
      ElMessage.success('报销草稿保存成功')
    } else {
      // 创建草稿
      response = await api.post('/api/oa/reimbursement', submitData)
      ElMessage.success('报销草稿创建成功')
      reimbursementForm.id = response.data.data.id
    }

    clearLocalDraft()

    // 刷新列表
    fetchReimbursementList()
    return true
  } catch (error) {
    if (error.response) {
      ElMessage.error('保存草稿失败: ' + (error.response.data?.message || error.message))
    } else {
      ElMessage.error('请正确填写表单信息')
    }
    return false
  }
}

// 提交审批
const submitReimbursement = async () => {
  if (!reimbursementFormRef.value) return

  try {
    // 全表单校验
    await reimbursementFormRef.value.validate()

    // 检查是否有费用明细（saveDraft也会检查，但这里双重保证）
    if (!reimbursementForm.items.length) {
      ElMessage.error('请至少添加一项费用明细')
      return
    }

    // 首先保存当前修改为草稿（确保数据库数据是最新的）
    const draftSaved = await saveDraftReimbursement()
    if (!draftSaved || !reimbursementForm.id) {
      return // 保存失败
    }

    // 预算验证
    const budgetValid = await validateReimbursementBudget()
    if (!budgetValid) {
      ElMessage.error('预算不足，无法提交审批')
      return
    }

    // 提交审批
    await api.post(`/api/oa/reimbursement/${reimbursementForm.id}/submit`)
    ElMessage.success('报销申请已提交审批')

    // 重置表单
    resetForm()

    // 刷新列表
    fetchReimbursementList()

    // 切换到列表页面
    activeTab.value = 'list'
  } catch (error) {
    ElMessage.error('提交审批失败: ' + (error.response?.data?.message || error.message))
  }
}

const resetForm = () => {
  clearLocalDraft()
  suppressDraftAutoSave = true
  // 重置表单数据
  Object.assign(reimbursementForm, {
    id: null,
    title: '',
    projectId: null,
    destination: '',
    tripStart: null,
    tripEnd: null,
    items: [],
    attachments: [],
    status: null,
    comment: null
  })

  // 重置表单验证
  if (reimbursementFormRef.value) {
    reimbursementFormRef.value.resetFields()
  }
  setTimeout(() => {
    suppressDraftAutoSave = false
  }, 0)
}

// 添加明细项
const addReimbursementItem = () => {
  reimbursementForm.items.push({
    expenseDate: '',
    itemCategory: '',
    description: '',
    amount: 0,
    hasReplacementTicket: false,
    remark: '',
    budgetId: null,
    budgetItemId: null
  })
}

// 移除明细项
const removeReimbursementItem = (index) => {
  reimbursementForm.items.splice(index, 1)
}

const normalizeImportText = (value) =>
  String(value ?? '')
    .replace(/^\uFEFF/, '')
    .replace(/\u00A0/g, ' ')
    .trim()
    .replace(/[（]/g, '(')
    .replace(/[）]/g, ')')
    .replace(/\s+/g, '')

const formatImportDate = (value, parseDateCode) => {
  if (value instanceof Date && !Number.isNaN(value.getTime())) {
    return `${value.getFullYear()}-${String(value.getMonth() + 1).padStart(2, '0')}-${String(value.getDate()).padStart(2, '0')}`
  }
  if (typeof value === 'number' && Number.isFinite(value)) {
    const parsed = parseDateCode(value)
    if (parsed) return `${parsed.y}-${String(parsed.m).padStart(2, '0')}-${String(parsed.d).padStart(2, '0')}`
  }
  const normalized = String(value ?? '')
    .trim()
    .replace(/[年./]/g, '-')
    .replace(/月/g, '-')
    .replace(/日/g, '')
  const matched = normalized.match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/)
  if (!matched) return ''
  const date = new Date(Number(matched[1]), Number(matched[2]) - 1, Number(matched[3]))
  if (
    date.getFullYear() !== Number(matched[1]) ||
    date.getMonth() !== Number(matched[2]) - 1 ||
    date.getDate() !== Number(matched[3])
  )
    return ''
  return `${matched[1]}-${matched[2].padStart(2, '0')}-${matched[3].padStart(2, '0')}`
}

const normalizeImportAmount = (value) => {
  if (typeof value === 'number' && Number.isFinite(value)) return value
  let normalized = String(value ?? '')
    .replace(/[￥¥\s]/g, '')
    .replace(/，/g, ',')

  const lastComma = normalized.lastIndexOf(',')
  const lastDot = normalized.lastIndexOf('.')
  if (lastComma > -1 && lastDot > -1) {
    // 兼容 1,234.56 与 1.234,56 两种区域格式
    normalized = lastComma > lastDot ? normalized.replace(/\./g, '').replace(',', '.') : normalized.replace(/,/g, '')
  } else if (lastComma > -1) {
    const decimalPart = normalized.slice(lastComma + 1)
    // 单个逗号且后面为 1~2 位时，按小数分隔符处理（如 157,52）
    normalized =
      normalized.indexOf(',') === lastComma && /^\d{1,2}$/.test(decimalPart)
        ? normalized.replace(',', '.')
        : normalized.replace(/,/g, '')
  }
  if (!/^\d+(\.\d{1,2})?$/.test(normalized)) return null
  const amount = Number(normalized)
  return Number.isFinite(amount) ? amount : null
}

const hasMoreThanTwoDecimalPlaces = (amount) => {
  const scaledAmount = amount * 100
  return Math.abs(scaledAmount - Math.round(scaledAmount)) > 1e-8
}

const normalizeReplacementTicket = (value) => {
  if (value === true || value === 1) return true
  if (value === false || value === 0) return false
  const normalized = normalizeImportText(value).toLowerCase()
  if (['含', '是', '有', 'true', 'yes', 'y', '1'].includes(normalized)) return true
  if (['不含', '否', '无', 'false', 'no', 'n', '0'].includes(normalized)) return false
  return null
}

const findImportHeader = (rows) => {
  for (let rowIndex = 0; rowIndex < Math.min(rows.length, 10); rowIndex += 1) {
    const columnMap = {}
    rows[rowIndex].forEach((header, columnIndex) => {
      const normalizedHeader = normalizeImportText(header)
      Object.entries(HEADER_ALIASES).forEach(([field, aliases]) => {
        if (aliases.some((alias) => normalizeImportText(alias) === normalizedHeader)) columnMap[field] = columnIndex
      })
    })
    if (Object.keys(HEADER_ALIASES).every((field) => columnMap[field] !== undefined)) return { rowIndex, columnMap }
  }
  return null
}

const parseExcelImport = async (file) => {
  const XLSX = await loadXlsx()
  const workbook = XLSX.read(await file.arrayBuffer(), { type: 'array', cellDates: true, raw: true })
  const firstSheetName = workbook.SheetNames[0]
  if (!firstSheetName) throw new Error('Excel 中没有可读取的工作表')
  const sheet = workbook.Sheets[firstSheetName]
  const rows = XLSX.utils.sheet_to_json(sheet, { header: 1, blankrows: true, defval: '' })
  const header = findImportHeader(rows)
  if (!header)
    throw new Error('未识别到表头。请使用下载的模板，或包含“费用日期、费用类别、费用说明、金额、是否替票、备注”六列。')

  const importedRows = []
  const errors = []
  for (let rowIndex = header.rowIndex + 1; rowIndex < rows.length; rowIndex += 1) {
    const rawValues = Object.fromEntries(
      Object.entries(header.columnMap).map(([field, columnIndex]) => [
        field,
        // Excel 日期是日历日，优先取单元格显示文本，避免 cellDates 产生的 Date
        // 被不同运行时区重新解释成前一天。
        getReimbursementImportCellValue(sheet, rowIndex, columnIndex, field)
      ])
    )
    if (Object.values(rawValues).every((value) => String(value ?? '').trim() === '')) continue
    const excelRowNumber = rowIndex + 1
    const itemCategory =
      CATEGORY_ALIASES[normalizeImportText(rawValues.itemCategory)] || normalizeImportText(rawValues.itemCategory)
    const item = {
      expenseDate: formatImportDate(rawValues.expenseDate, XLSX.SSF.parse_date_code),
      itemCategory,
      description: String(rawValues.description ?? '').trim(),
      amount: normalizeImportAmount(rawValues.amount),
      hasReplacementTicket: normalizeReplacementTicket(rawValues.hasReplacementTicket),
      remark: String(rawValues.remark ?? '').trim(),
      budgetId: null,
      budgetItemId: null
    }
    const rowErrors = []
    if (!item.expenseDate) rowErrors.push('费用日期格式应为 yyyy-MM-dd')
    if (!VALID_CATEGORIES.has(item.itemCategory)) rowErrors.push('费用类别不在系统支持范围内')
    if (item.amount === null || item.amount <= 0 || hasMoreThanTwoDecimalPlaces(item.amount)) {
      rowErrors.push('金额必须大于 0，且最多两位小数')
    }
    if (item.hasReplacementTicket === null) rowErrors.push('是否替票应填写“含”或“不含”')
    if (item.hasReplacementTicket && !item.remark) rowErrors.push('含替票时必须填写备注')
    if (rowErrors.length) errors.push(`第 ${excelRowNumber} 行：${rowErrors.join('；')}`)
    else importedRows.push(item)
  }
  if (!importedRows.length && !errors.length) throw new Error('未读取到费用明细')
  if (importedRows.length > MAX_IMPORT_ROWS) throw new Error(`单次最多导入 ${MAX_IMPORT_ROWS} 条明细`)
  if (errors.length)
    throw new Error(
      `发现 ${errors.length} 条数据错误：\n${errors.slice(0, 10).join('\n')}${errors.length > 10 ? '\n…其余错误请修正后重新导入。' : ''}`
    )
  return importedRows
}

const downloadImportTemplate = () => {
  const anchor = document.createElement('a')
  anchor.href = IMPORT_TEMPLATE_URL
  anchor.download = '报销明细导入模板.xlsx'
  document.body.appendChild(anchor)
  anchor.click()
  document.body.removeChild(anchor)
}

const handleExcelFileChange = async (uploadFile) => {
  const file = uploadFile.raw
  if (!file || !file.name.toLowerCase().endsWith('.xlsx')) {
    ElMessage.error('仅支持 .xlsx 格式的 Excel 文件')
    return
  }
  try {
    excelImportRows.value = await parseExcelImport(file)
    importDialogVisible.value = true
  } catch (error) {
    console.error('解析报销明细 Excel 失败:', error)
    ElMessage.error(error.message || 'Excel 解析失败，请检查模板和数据格式')
  } finally {
    excelImportUploadRef.value?.clearFiles()
  }
}

const cancelExcelImport = () => {
  importDialogVisible.value = false
  excelImportRows.value = []
}

const confirmExcelImport = async () => {
  if (!excelImportRows.value.length) return
  if (reimbursementForm.projectId && !availableBudgets.value.length)
    await fetchAvailableBudgets(reimbursementForm.projectId)
  let pendingBudgetSelections = 0
  const importedItems = excelImportRows.value.map((item) => ({ ...item }))
  importedItems.forEach((item) => {
    if (autoAssignBudget(item, false) === 'multiple') pendingBudgetSelections += 1
  })
  reimbursementForm.items.push(...importedItems)
  importDialogVisible.value = false
  excelImportRows.value = []
  ElMessage.success(
    `已追加 ${importedItems.length} 条费用明细${pendingBudgetSelections ? `，其中 ${pendingBudgetSelections} 条需选择具体预算` : ''}`
  )
}

// 编辑报销申请
const editReimbursement = async (row) => {
  const reimbursementId = row.id
  let latestData = row

  if (reimbursementId) {
    try {
      const response = await api.get(`/api/oa/reimbursement/${reimbursementId}`)
      latestData = response.data?.data || response.data || row
    } catch (error) {
      console.error('获取报销详情失败:', error)
      ElMessage.warning('获取报销详情失败，使用列表数据继续编辑')
    }
  }

  const projectId = latestData.projectId || latestData.project?.id

  // 设置编辑模式标志，阻止watch在编辑时清空预算选择
  isEditingMode = true

  try {
    // 先加载预算列表，确保下拉框有数据
    if (projectId) {
      await fetchAvailableBudgets(projectId)
    }

    // 处理items数据,从budget/budgetItem对象中提取ID
    const processedItems = (latestData.items || []).map((item) => ({
      expenseDate: item.expenseDate,
      itemCategory: item.itemCategory,
      description: item.description,
      amount: item.amount,
      hasReplacementTicket: item.hasReplacementTicket ?? false,
      remark: item.remark || '',
      // 兼容两种数据格式:直接的budgetId或budget对象
      budgetId: item.budgetId || item.budget?.id || null,
      budgetItemId: item.budgetItemId || item.budgetItem?.id || null
    }))

    // 将数据复制到申请表单
    Object.assign(reimbursementForm, {
      id: latestData.id,
      title: latestData.title,
      projectId: projectId,
      destination: latestData.destination || '',
      tripStart: latestData.tripStart || null,
      tripEnd: latestData.tripEnd || null,
      items: processedItems,
      attachments: (latestData.attachments || []).map((att) => {
        // 兼容新旧格式，统一转换为新格式
        if (typeof att === 'string') {
          return { url: att, originalName: att.substring(att.lastIndexOf('/') + 1) }
        } else {
          return { url: att.url, originalName: att.originalName || att.url.substring(att.url.lastIndexOf('/') + 1) }
        }
      }),
      status: latestData.status,
      comment: latestData.comment
    })

    // 切换到申请页面
    activeTab.value = 'apply'
  } finally {
    // 延迟重置编辑模式标志，确保watch不会在数据设置后立即触发
    setTimeout(() => {
      isEditingMode = false
    }, 100)
  }
}

// 复制报销申请(用于被拒绝的报销单)
// 列表行是轻量 DTO（不含 items），先按 id 拉取完整数据再复制
const copyReimbursement = async (row) => {
  let source = row
  try {
    const response = await api.get(`/api/oa/reimbursement/${row.id}`)
    source = response.data?.data || response.data || row
  } catch (error) {
    console.error('获取报销详情失败:', error)
    ElMessage.error('获取报销详情失败，无法复制')
    return
  }

  // 深拷贝费用明细,从budget/budgetItem对象中提取ID
  const copiedItems = (source.items || []).map((item) => ({
    expenseDate: item.expenseDate,
    itemCategory: item.itemCategory,
    description: item.description,
    amount: item.amount,
    // 兼容两种数据格式:直接的budgetId或budget对象
    budgetId: item.budgetId || item.budget?.id || null,
    budgetItemId: item.budgetItemId || item.budgetItem?.id || null
  }))

  const projectId = source.projectId || source.project?.id

  // 设置编辑模式标志，阻止watch在复制时清空预算选择
  isEditingMode = true

  try {
    // 先加载预算列表，确保预算来源能正常回显
    if (projectId) {
      await fetchAvailableBudgets(projectId)
    }

    // 将数据复制到申请表单,但清空ID、状态和驳回原因,作为新申请
    Object.assign(reimbursementForm, {
      id: null, // 清空ID,使其成为新申请
      title: source.title + ' (副本)',
      projectId: projectId,
      destination: source.destination || '',
      tripStart: source.tripStart || null,
      tripEnd: source.tripEnd || null,
      items: copiedItems,
      attachments: (source.attachments || []).map((att) => {
        // 兼容新旧格式，统一转换为新格式
        if (typeof att === 'string') {
          return { url: att, originalName: att.substring(att.lastIndexOf('/') + 1) }
        } else {
          return { url: att.url, originalName: att.originalName || att.url.substring(att.url.lastIndexOf('/') + 1) }
        }
      }),
      status: null,
      comment: null
    })

    // 切换到申请页面
    activeTab.value = 'apply'

    ElMessage.success('已复制报销单,您可以修改后重新提交')
  } finally {
    // 延迟重置编辑模式标志
    setTimeout(() => {
      isEditingMode = false
    }, 100)
  }
}

// 删除报销申请
const deleteReimbursement = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除这个报销申请吗?', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    await api.delete(`/api/oa/reimbursement/${row.id}`)
    ElMessage.success('删除成功')
    fetchReimbursementList()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败: ' + error.message)
    }
  }
}

// 文件上传成功事件处理
const handleFileUploadSuccess = (data, file) => {
  // FileUpload 组件已经通过 v-model 更新了 attachments，这里可以做一些额外处理
  // 文件上传成功
  ElMessage.success('文件上传成功')
}

// 文件删除事件处理
const handleFileRemove = (file) => {
  // FileUpload 组件已经通过 v-model 更新了 attachments，这里可以做一些额外处理
  // 文件已删除
  ElMessage.success('文件删除成功')
}

// 修正原有函数中的一些问题
const addItem = () => {
  if (activeTab.value === 'apply') {
    addReimbursementItem()
  } else {
    // 为原有的弹窗添加项目
    formData.value.items.push({
      expenseDate: '',
      itemCategory: '',
      description: '',
      amount: 0,
      hasReplacementTicket: false,
      remark: ''
    })
  }
}

const removeItem = (index) => {
  if (activeTab.value === 'apply') {
    removeReimbursementItem(index)
  } else {
    // 为原有的弹窗移除项目
    formData.value.items.splice(index, 1)
  }
}

// 预算相关方法
const getBudgetItems = (budgetId) => {
  if (!budgetId) return []
  return budgetItems.value.filter((item) => item.budget && item.budget.id === budgetId)
}

// 过滤后的预算：仅展示与当前行费用类别匹配的预算类型
const availableBudgetsFiltered = (row) => {
  if (!row || !row.itemCategory) return availableBudgets.value
  return (availableBudgets.value || []).filter((b) => b && b.budgetType === row.itemCategory)
}

// 过滤后的预算明细：同预算且与费用类别一致
const getFilteredBudgetItems = (row) => {
  if (!row || !row.budgetId) return []
  const all = getBudgetItems(row.budgetId)
  if (!row.itemCategory) return all
  return all.filter((it) => it && it.category === row.itemCategory)
}

const onBudgetChange = (row, index) => {
  // 清空预算明细选择
  row.budgetItemId = null
  // 可以在这里添加预算可用性检查
  validateBudgetAmount(row)
}

const onReplacementTicketChange = (row) => {
  if (!row.hasReplacementTicket) {
    row.remark = ''
  }
}

// 费用类别变化后，自动关联预算及预算明细（若唯一匹配）
const autoAssignBudget = (row, notify = true) => {
  // 变更类别后，先清空已有选择
  row.budgetItemId = null

  // 无项目或无类别时，不做自动匹配，仅恢复预算候选
  if (!reimbursementForm.projectId || !row.itemCategory) {
    row.budgetId = null
    return 'skipped'
  }

  const candidates = availableBudgetsFiltered(row)
  if (!candidates || candidates.length === 0) {
    row.budgetId = null
    if (notify) ElMessage.info(`当前项目下无“${row.itemCategory}”类别的预算，请联系项目经理创建`)
    return 'none'
  }

  if (candidates.length === 1) {
    row.budgetId = candidates[0].id

    // 在唯一预算下尝试匹配唯一预算明细
    const items = getFilteredBudgetItems(row)
    if (items.length === 1) {
      row.budgetItemId = items[0].id
    }
  } else {
    // 存在多个同类预算：不自动选择，仅过滤下拉供用户确认
    // 可选策略：也可以选择余额最大的预算作为默认
    row.budgetId = null
    if (notify) ElMessage.info(`存在多个“${row.itemCategory}”类别预算，请选择具体预算`)
    return 'multiple'
  }

  // 进行金额校验提示
  if (notify) validateBudgetAmount(row)
  return 'matched'
}

const onItemCategoryChange = (row, index) => {
  autoAssignBudget(row)
}

const validateBudgetAmount = async (row) => {
  if (!row.amount || row.amount <= 0) return

  if (row.budgetId) {
    const budget = availableBudgets.value.find((b) => b.id === row.budgetId)
    if (budget && row.amount > budget.remainingAmount) {
      ElMessage.warning(`金额超过预算余额 ¥${budget.remainingAmount}`)
    }
  }

  if (row.budgetItemId) {
    const budgetItem = budgetItems.value.find((item) => item.id === row.budgetItemId)
    if (budgetItem && row.amount > budgetItem.remainingAmount) {
      ElMessage.warning(`金额超过预算明细余额 ¥${budgetItem.remainingAmount}`)
    }
  }
}

// 验证整个报销申请的预算
const validateReimbursementBudget = async () => {
  if (!reimbursementForm.projectId || !reimbursementForm.items.length) {
    return true
  }

  try {
    const response = await api.post('/api/oa/reimbursement/validate-budget', reimbursementForm)
    return response.data.data
  } catch (error) {
    console.error('预算验证失败:', error)
    return false
  }
}

// 从列表中提交审批
const submitReimbursementForApproval = async (row) => {
  try {
    await ElMessageBox.confirm('确定要提交这个报销申请到审批流程吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    await api.post(`/api/oa/reimbursement/${row.id}/submit`)
    ElMessage.success('报销申请已提交审批')
    fetchReimbursementList()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('提交审批失败: ' + (error.response?.data?.message || error.message))
    }
  }
}
// 分页大小变化处理
const handleApprovalSizeChange = (size) => {
  approvalPagination.pageSize = size
  fetchReimbursementList()
}

// 分页页码变化处理
const handleApprovalCurrentChange = (page) => {
  approvalPagination.currentPage = page
  fetchReimbursementList()
}
</script>

<style scoped>
.trip-time {
  font-size: 12px;
  color: #909399;
}
.reimbursement-page {
  padding: 0;
  max-width: 100%;
}

.reimbursement-tabs {
  margin-top: 8px;
}

.reimbursement-tabs :deep(.el-tabs__header) {
  margin-bottom: 8px;
}

.reimbursement-tabs :deep(.el-tabs__item) {
  font-weight: 500;
}

.tab-content {
  padding: 0;
}

.reimbursement-tab-content {
  padding: 12px 0 4px;
}

.reimbursement-section {
  margin-bottom: 24px;
}

.reimbursement-section.oa-card {
  border-radius: var(--oa-radius-card);
  box-shadow: var(--oa-shadow-sm);
}

.form-content {
  background: transparent;
  padding: 4px 0 0;
  border-radius: 0;
  border: none;
}

.table-actions {
  margin-bottom: 12px;
  display: flex;
  justify-content: flex-start;
  gap: 8px;
  flex-wrap: wrap;
}

.import-preview-tip {
  margin-top: 10px;
  color: var(--oa-text-secondary);
  font-size: 13px;
}

.form-actions {
  display: flex;
  justify-content: flex-start;
  gap: 12px;
  margin-top: 8px;
}

.reimbursement-filter {
  padding: 16px;
}

.operation-section {
  margin-bottom: 24px;
}

.reimbursement-filter-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.summary-cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 12px;
  margin: 0;
}

.summary-card {
  border-radius: var(--oa-radius-card);
  box-shadow: var(--oa-shadow-sm);
  border: 1px solid var(--oa-border-light);
}

.summary-card:hover {
  box-shadow: var(--oa-shadow-light);
  transform: translateY(-1px);
}

.card-content {
  padding: 16px;
  text-align: center;
}

.card-title {
  font-size: 12px;
  color: var(--oa-text-secondary);
  margin-bottom: 8px;
  font-weight: 500;
}

.card-value {
  font-size: 22px;
  font-weight: 600;
  color: var(--oa-primary-color);
  line-height: 1.2;
}

/* 附件列表样式优化 */
.file-list-container {
  display: flex !important;
  flex-wrap: wrap !important;
  gap: 16px !important;
  margin-top: 16px;
  width: 100%;
}

.file-card {
  position: relative;
  width: 120px !important;
  height: 160px !important;
  /* 固定高度 */
  background: #fff;
  border: 1px solid #dcdfe6;
  border-radius: 8px;
  padding: 8px;
  box-sizing: border-box;
  /* 确保 padding 不增加宽度 */
  transition: all 0.3s;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.file-card:hover {
  border-color: #409eff;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  transform: translateY(-2px);
}

.file-preview {
  width: 100px !important;
  height: 100px !important;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  border-radius: 6px;
  margin-bottom: 8px;
  overflow: hidden;
  /* 关键：防止图片溢出 */
  flex-shrink: 0;
  /* 防止被挤压 */
}

/* 强制图片填满容器 */
.file-preview :deep(.el-image),
.file-preview .preview-image {
  width: 100%;
  height: 100%;
  display: flex;
  justify-content: center;
  align-items: center;
}

.file-preview :deep(.el-image__inner) {
  width: 100%;
  height: 100%;
  object-fit: cover !important;
}

.file-info {
  width: 100%;
  text-align: center;
}

.file-name {
  font-size: 12px;
  color: #606266;
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  line-height: 1.2;
}

.file-size {
  font-size: 11px;
  color: #909399;
  line-height: 1;
}

.file-actions {
  position: absolute;
  top: -8px;
  right: -8px;
  opacity: 0;
  transition: opacity 0.3s;
  z-index: 10;
}

.file-card:hover .file-actions {
  opacity: 1;
}

/* 通用样式优化 */
.reimbursement-page :deep(.el-table) {
  --el-table-border-color: var(--oa-border-light);
  --el-table-header-bg-color: var(--oa-table-header-bg);
  border-radius: var(--oa-radius-card);
  overflow: hidden;
}

.reimbursement-page :deep(.el-table th) {
  background-color: var(--oa-table-header-bg);
  font-weight: 600;
  color: var(--oa-text-primary);
}

.reimbursement-page :deep(.el-table .el-table__row:hover > td) {
  background-color: var(--oa-primary-light-9) !important;
}

.reimbursement-page :deep(.el-form-item) {
  margin-bottom: 16px;
}

.reimbursement-page :deep(.el-form-item__label) {
  font-size: 12px;
  color: var(--oa-text-secondary);
}

.reimbursement-page :deep(.el-input__wrapper),
.reimbursement-page :deep(.el-select),
.reimbursement-page :deep(.el-date-editor) {
  min-height: var(--oa-control-height);
}

.reimbursement-page :deep(.el-divider) {
  margin: 16px 0;
}

.reimbursement-page :deep(.el-divider__text) {
  font-weight: 600;
  color: var(--oa-text-primary);
  background-color: var(--oa-bg-page);
  padding: 0 12px;
}

/* 移动卡片是桌面表格的替代视图，默认不能与桌面视图同时渲染。 */
.mobile-reimbursement-items,
.mobile-reimbursement-list {
  display: none;
}

/* 响应式布局优化 */
@media (max-width: 768px) {
  .reimbursement-tab-content {
    padding: 12px 0;
  }

  .reimbursement-page :deep(.el-form-item) {
    display: block;
  }

  .reimbursement-page :deep(.el-form-item__label) {
    display: block;
    width: auto !important;
    height: auto;
    margin-bottom: 6px;
    line-height: var(--oa-line-height-base);
    text-align: left;
  }

  .reimbursement-page :deep(.el-form-item__content) {
    display: block;
    margin-left: 0 !important;
  }

  .reimbursement-page :deep(.el-date-editor),
  .reimbursement-page :deep(.el-input-number) {
    width: 100% !important;
  }

  .reimbursement-filter {
    padding: 12px;
  }

  .reimbursement-filter-row {
    row-gap: 12px;
  }

  .reimbursement-filter-field :deep(.el-select),
  .reimbursement-filter-field :deep(.el-date-editor),
  .reimbursement-filter-field :deep(.el-input) {
    width: 100%;
  }

  .table-actions,
  .reimbursement-filter-actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .table-actions :deep(.el-button),
  .reimbursement-filter-actions :deep(.el-button) {
    width: 100%;
    min-height: 44px;
    margin-left: 0 !important;
  }

  .reimbursement-page :deep(.el-tabs__nav-wrap) {
    overflow-x: auto;
  }

  .reimbursement-page :deep(.el-tabs__nav-scroll) {
    overflow: visible;
  }

  .summary-cards {
    grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  }

  .form-actions {
    flex-direction: column;
    align-items: stretch;
  }

  .form-actions .el-button {
    margin-bottom: 8px;
  }

  .approval-content {
    max-height: 56dvh;
  }

  .desktop-detail-table {
    display: none;
  }

  .desktop-reimbursement-list {
    display: none;
  }

  .mobile-reimbursement-items {
    display: grid;
    gap: 12px;
    margin-bottom: 20px;
  }

  .mobile-reimbursement-item {
    padding: 14px;
    border: 1px solid var(--oa-border-light);
    border-radius: var(--oa-border-radius-base);
    background: var(--oa-bg-white);
  }

  .mobile-reimbursement-item header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 8px;
  }

  .mobile-reimbursement-item h4 {
    margin: 0;
    color: var(--oa-text-primary);
  }

  .mobile-reimbursement-item :deep(.el-select),
  .mobile-reimbursement-item :deep(.el-date-editor),
  .mobile-reimbursement-item :deep(.el-input-number) {
    width: 100%;
  }

  .mobile-reimbursement-list {
    display: grid;
    gap: 12px;
    margin-top: 12px;
  }

  .mobile-reimbursement-record {
    padding: 14px;
    background: var(--oa-bg-white);
    border: 1px solid var(--oa-border-light);
    border-radius: var(--oa-border-radius-base);
  }

  .mobile-reimbursement-record header,
  .mobile-reimbursement-record footer {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    gap: 8px;
  }

  .mobile-reimbursement-record h4 {
    margin: 0;
    color: var(--oa-text-primary);
  }
  .mobile-reimbursement-record header p {
    margin: 4px 0 0;
    color: var(--oa-text-secondary);
    font-size: var(--oa-font-size-sm);
  }
  .mobile-reimbursement-record dl {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    gap: 8px 12px;
    margin: 14px 0;
    font-size: var(--oa-font-size-sm);
  }
  .mobile-reimbursement-record dt {
    color: var(--oa-text-secondary);
  }
  .mobile-reimbursement-record dd {
    margin: 0;
    color: var(--oa-text-regular);
    overflow-wrap: anywhere;
  }
  .mobile-reimbursement-record__amount {
    color: var(--oa-warning-color);
    font-weight: var(--oa-font-weight-medium);
  }
  .mobile-reimbursement-record footer {
    flex-wrap: wrap;
    padding-top: 12px;
    border-top: 1px solid var(--oa-border-lighter);
  }
  .mobile-reimbursement-record footer :deep(.el-button) {
    flex: 1 1 calc(50% - 4px);
    min-height: 36px;
    margin-left: 0;
  }
  .mobile-reimbursement-list :deep(.el-pagination) {
    justify-self: center;
  }

  .reimbursement-apply-actions {
    margin-bottom: 84px;
  }

  .mobile-reimbursement-sticky-bar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: calc(var(--oa-mobile-nav-height) + env(safe-area-inset-bottom, 0px));
    z-index: calc(var(--oa-z-index-navigation) + 10);
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    padding: 10px 12px;
    background: var(--oa-bg-white);
    border-top: 1px solid var(--oa-border-light);
    box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.08);
  }

  .mobile-reimbursement-sticky-bar__summary {
    display: flex;
    flex-direction: column;
    min-width: 0;
  }

  .mobile-reimbursement-sticky-bar__count {
    font-size: var(--oa-font-size-xs);
    color: var(--oa-text-secondary);
  }

  .mobile-reimbursement-sticky-bar__amount {
    font-size: var(--oa-font-size-md);
    color: var(--oa-primary-color);
    white-space: nowrap;
  }

  .mobile-reimbursement-sticky-bar__actions {
    display: flex;
    gap: 8px;
    flex-shrink: 0;
  }

  .mobile-reimbursement-sticky-bar__actions :deep(.el-button) {
    min-height: 44px;
    margin-left: 0;
  }
}

.mobile-draft-banner {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
  padding: 10px 12px;
  border: 1px solid var(--oa-primary-light-5);
  border-radius: var(--oa-border-radius-base);
  background: var(--oa-primary-light-9);
  color: var(--oa-text-primary);
  font-size: var(--oa-font-size-sm);
}

.mobile-draft-banner__actions {
  display: flex;
  gap: 8px;
}

.mobile-draft-banner__actions :deep(.el-button) {
  min-height: 36px;
  margin-left: 0;
}

@media (min-width: 769px) {
  .mobile-reimbursement-sticky-bar {
    display: none;
  }
}

/* 交互效果增强 */
.form-section:hover,
.operation-section:hover,
.table-section:hover,
.statistics-section:hover,
.summary-section:hover,
.chart-section:hover {
  border-color: var(--oa-primary-light-7);
  transition: border-color 0.3s ease;
}

/* 审批对话框样式 */
.approval-content {
  max-height: 600px;
  overflow-y: auto;
}

.approval-section {
  margin-bottom: 24px;
}

.approval-section h4 {
  margin: 0 0 16px 0;
  font-size: 16px;
  color: #303133;
  font-weight: 600;
  border-left: 4px solid #409eff;
  padding-left: 12px;
}

.amount-highlight {
  font-size: 18px;
  font-weight: 600;
  color: #e6a23c;
}

.approval-section .el-descriptions {
  margin-bottom: 16px;
}

.approval-section .el-table {
  margin-bottom: 16px;
}

/* 上传进度 */
.file-progress {
  position: absolute;
  bottom: 8px;
  left: 12px;
  right: 12px;
}

/* 操作按钮 */
.file-actions {
  position: absolute;
  top: 8px;
  right: 8px;
  opacity: 0;
  transition: opacity 0.3s;
}

.file-card:hover .file-actions {
  opacity: 1;
}

/* 表格内表单项样式 */
.table-form-item {
  margin-bottom: 0 !important;
}

:deep(.detail-table .el-table__cell) {
  padding: 12px 0 !important;
}

:deep(.table-form-item .el-form-item__content) {
  margin-left: 0 !important;
}

:deep(.table-form-item .el-form-item__error) {
  position: absolute;
  top: 100%;
  left: 0;
  z-index: 10;
  background: white;
  padding: 0 4px;
  border-radius: 4px;
  box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);
}
</style>
