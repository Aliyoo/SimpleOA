<template>
  <div class="base-table-container oa-table-card" :class="containerClass">
    <!-- 工具栏 -->
    <div v-if="showToolbar" class="table-toolbar">
      <div class="toolbar-left">
        <slot name="toolbar-left">
          <el-button
            v-if="showSelection"
            :disabled="selectedRows.length == 0"
            type="danger"
            size="small"
            @click="handleBatchDelete"
          >
            批量删除 ({{ selectedRows.length }})
          </el-button>
          <el-button v-if="showExport" type="primary" size="small" :loading="exporting" @click="handleExport">
            导出
          </el-button>
          <el-button v-if="showRefresh" type="default" size="small" :icon="Refresh" @click="handleRefresh">
            刷新
          </el-button>
        </slot>
      </div>
      <div class="toolbar-right">
        <slot name="toolbar-right">
          <el-button
            v-if="showColumnSetting"
            type="default"
            size="small"
            :icon="Setting"
            circle
            @click="columnSettingVisible = true"
          />
        </slot>
      </div>
    </div>

    <!-- 移动端自动卡片模式 -->
    <div v-if="shouldRenderMobileCards" v-loading="loading" class="base-table-mobile-cards" role="list">
      <template v-if="tableData && tableData.length > 0">
        <article
          v-for="(row, rowIndex) in tableData"
          :key="getCardRowKey(row, rowIndex)"
          class="base-table-mobile-card"
          role="listitem"
          @click="handleRowClick(row, null, $event)"
        >
          <slot
            name="mobile-card"
            :row="row"
            :index="rowIndex"
            :columns="visibleColumnsForCards"
          >
            <header class="base-table-mobile-card__header">
              <el-checkbox
                v-if="showSelection"
                class="base-table-mobile-card__checkbox"
                :model-value="isRowSelected(row, rowIndex)"
                :disabled="!isRowSelectable(row, rowIndex)"
                :aria-label="`选择第 ${rowIndex + 1} 条记录`"
                @click.stop
                @change="(checked) => toggleMobileRowSelection(row, rowIndex, checked)"
              />
              <div class="base-table-mobile-card__title">
                <template v-if="primaryColumn">
                  <slot
                    v-if="primaryColumn.slot"
                    :name="primaryColumn.slot"
                    :row="row"
                    :column="{ label: primaryColumn.label, property: primaryColumn.prop }"
                    :$index="rowIndex"
                    :value="getColumnValue(row, primaryColumn)"
                  />
                  <component
                    :is="primaryColumn.render"
                    v-else-if="primaryColumn.render"
                    :row="row"
                    :column="primaryColumn"
                    :value="getColumnValue(row, primaryColumn)"
                    :index="rowIndex"
                  />
                  <template v-else-if="primaryColumn.formatter">
                    {{
                      primaryColumn.formatter(
                        row,
                        { label: primaryColumn.label, property: primaryColumn.prop },
                        getColumnValue(row, primaryColumn),
                        rowIndex
                      )
                    }}
                  </template>
                  <template v-else>{{ formatCardValue(getColumnValue(row, primaryColumn)) }}</template>
                </template>
              </div>
              <div v-if="statusColumn" class="base-table-mobile-card__status">
                <slot
                  v-if="statusColumn.slot"
                  :name="statusColumn.slot"
                  :row="row"
                  :column="{ label: statusColumn.label, property: statusColumn.prop }"
                  :$index="rowIndex"
                  :value="getColumnValue(row, statusColumn)"
                />
                <component
                  :is="statusColumn.render"
                  v-else-if="statusColumn.render"
                  :row="row"
                  :column="statusColumn"
                  :value="getColumnValue(row, statusColumn)"
                  :index="rowIndex"
                />
                <template v-else-if="statusColumn.formatter">
                  {{
                    statusColumn.formatter(
                      row,
                      { label: statusColumn.label, property: statusColumn.prop },
                      getColumnValue(row, statusColumn),
                      rowIndex
                    )
                  }}
                </template>
                <template v-else>{{ formatCardValue(getColumnValue(row, statusColumn)) }}</template>
              </div>
            </header>

            <dl v-if="detailColumnsForCards.length" class="base-table-mobile-card__details">
              <template v-for="col in detailColumnsForCards" :key="col.prop || col.slot || col.label">
                <dt>{{ col.label }}</dt>
                <dd>
                  <slot
                    v-if="col.slot"
                    :name="col.slot"
                    :row="row"
                    :column="{ label: col.label, property: col.prop }"
                    :$index="rowIndex"
                    :value="getColumnValue(row, col)"
                  />
                  <component
                    :is="col.render"
                    v-else-if="col.render"
                    :row="row"
                    :column="col"
                    :value="getColumnValue(row, col)"
                    :index="rowIndex"
                  />
                  <template v-else-if="col.formatter">
                    {{
                      col.formatter(
                        row,
                        { label: col.label, property: col.prop },
                        getColumnValue(row, col),
                        rowIndex
                      )
                    }}
                  </template>
                  <template v-else>{{ formatCardValue(getColumnValue(row, col)) }}</template>
                </dd>
              </template>
            </dl>

            <footer
              v-if="actionInlineColumns.length || showActionColumn"
              class="base-table-mobile-card__actions"
              @click.stop
            >
              <template v-for="actionCol in actionInlineColumns" :key="actionCol.prop || actionCol.slot || actionCol.label">
                <slot
                  v-if="actionCol.slot"
                  :name="actionCol.slot"
                  :row="row"
                  :column="{ label: actionCol.label, property: actionCol.prop }"
                  :$index="rowIndex"
                  :value="getColumnValue(row, actionCol)"
                />
              </template>
              <slot
                v-if="showActionColumn"
                name="action"
                :row="row"
                :column="{ label: actionColumnLabel }"
                :$index="rowIndex"
              >
                <el-button
                  v-for="(action, index) in actions"
                  :key="index"
                  :type="action.type || 'primary'"
                  :size="action.size || 'small'"
                  :icon="action.icon"
                  :disabled="action.disabled && action.disabled(row, rowIndex)"
                  :loading="action.loading && action.loading(row, rowIndex)"
                  :link="action.link"
                  :text="action.text"
                  @click="handleAction(action, row, rowIndex)"
                >
                  {{ action.label }}
                </el-button>
              </slot>
            </footer>
          </slot>
        </article>
      </template>
      <slot v-else-if="!loading" name="empty">
        <el-empty :description="emptyText || '暂无数据'" />
      </slot>
    </div>

    <!-- 桌面端表格 -->
    <el-table
      v-else
      ref="tableRef"
      v-bind="tableProps"
      :data="tableData"
      v-loading="loading"
      :row-key="rowKey"
      :default-sort="computedDefaultSort"
      :height="height"
      :max-height="maxHeight"
      :stripe="stripe"
      :border="border"
      :size="size"
      :fit="fit"
      :show-header="showHeader"
      :highlight-current-row="highlightCurrentRow"
      :empty-text="emptyText"
      :default-expand-all="defaultExpandAll"
      :expand-row-keys="expandRowKeys"
      :default-expanded-row-keys="defaultExpandedRowKeys"
      :indent="indent"
      :lazy="lazy"
      :load="load"
      :tree-props="treeProps"
      :row-class-name="rowClassName"
      :row-style="rowStyle"
      :cell-class-name="cellClassName"
      :cell-style="cellStyle"
      :header-row-class-name="headerRowClassName"
      :header-row-style="headerRowStyle"
      :header-cell-class-name="headerCellClassName"
      :header-cell-style="headerCellStyle"
      :sum-text="sumText"
      :show-summary="showSummary"
      :summary-method="summaryMethod"
      :span-method="spanMethod"
      :select-on-indeterminate="selectOnIndeterminate"
      :reserve-selection="reserveSelection"
      :tooltip-effect="tooltipEffect"
      :show-overflow-tooltip="showOverflowTooltip"
      :flexible="flexible"
      :scrollbar-always-on="scrollbarAlwaysOn"
      @select="handleSelect"
      @select-all="handleSelectAll"
      @selection-change="handleSelectionChange"
      @cell-mouse-enter="handleCellMouseEnter"
      @cell-mouse-leave="handleCellMouseLeave"
      @cell-click="handleCellClick"
      @cell-dblclick="handleCellDblclick"
      @row-click="handleRowClick"
      @row-contextmenu="handleRowContextmenu"
      @row-dblclick="handleRowDblclick"
      @header-click="handleHeaderClick"
      @header-contextmenu="handleHeaderContextmenu"
      @sort-change="handleSortChange"
      @filter-change="handleFilterChange"
      @current-change="handleCurrentChange"
      @header-dragend="handleHeaderDragend"
      @expand-change="handleExpandChange"
    >
      <!-- 选择列 -->
      <el-table-column
        v-if="showSelection"
        type="selection"
        :width="selectionWidth"
        :selectable="selectable"
        :reserve-selection="reserveSelection"
        :fixed="!isMobile"
      />

      <!-- 索引列 -->
      <el-table-column
        v-if="showIndex"
        type="index"
        :label="indexLabel"
        :width="indexWidth"
        :index="indexMethod"
        :fixed="!isMobile"
      />

      <!-- 动态列 -->
      <template v-for="column in columns" :key="column.prop || column.type">
        <el-table-column
          v-if="!column.hidden && column.show !== false"
          :prop="column.prop"
          :label="column.label"
          :type="column.type"
          :width="column.width"
          :min-width="column.minWidth"
          :fixed="isMobile ? false : column.fixed"
          :sortable="column.sortable"
          :sort-method="column.sortMethod"
          :sort-by="column.sortBy"
          :sort-orders="column.sortOrders"
          :resizable="column.resizable !== false"
          :formatter="column.formatter"
          :show-overflow-tooltip="column.showOverflowTooltip !== false"
          :align="column.align || 'left'"
          :header-align="column.headerAlign || column.align || 'left'"
          :class-name="column.className"
          :label-class-name="column.labelClassName"
          :selectable="column.selectable"
          :reserve-selection="column.reserveSelection"
          :filters="column.filters"
          :filter-method="column.filterMethod"
          :filtered-value="column.filteredValue"
          :filter-multiple="column.filterMultiple !== false"
          :filter-placeholder="column.filterPlaceholder"
          :filter-searchable="column.filterSearchable"
          :column-key="column.columnKey || column.prop"
        >
          <!-- 自定义表头 -->
          <template v-if="column.headerSlot" #header="{ column: col, $index }">
            <slot :name="column.headerSlot" :column="col" :index="$index" />
          </template>

          <!-- 自定义列内容 -->
          <template #default="scope">
            <slot
              v-if="column.slot"
              :name="column.slot"
              :row="scope.row"
              :column="scope.column"
              :$index="scope.$index"
              :value="getColumnValue(scope.row, column)"
            />
            <template v-else-if="column.type === 'expand'">
              <slot name="expand" :row="scope.row" :column="scope.column" :$index="scope.$index" />
            </template>
            <template v-else-if="column.render">
              <component
                :is="column.render"
                :row="scope.row"
                :column="column"
                :value="getColumnValue(scope.row, column)"
                :index="scope.$index"
              />
            </template>
            <template v-else-if="column.formatter">
              {{ column.formatter(scope.row, scope.column, getColumnValue(scope.row, column), scope.$index) }}
            </template>
            <template v-else>
              {{ getColumnValue(scope.row, column) }}
            </template>
          </template>
        </el-table-column>
      </template>

      <!-- 操作列 -->
      <el-table-column
        v-if="showActionColumn"
        :label="actionColumnLabel"
        :width="actionColumnWidth"
        :fixed="isMobile ? false : actionColumnFixed"
        :align="actionColumnAlign"
        :show-overflow-tooltip="false"
      >
        <template #default="scope">
          <slot name="action" :row="scope.row" :column="scope.column" :$index="scope.$index">
            <el-button
              v-for="(action, index) in actions"
              :key="index"
              :type="action.type || 'primary'"
              :size="action.size || 'small'"
              :icon="action.icon"
              :disabled="action.disabled && action.disabled(scope.row, scope.$index)"
              :loading="action.loading && action.loading(scope.row, scope.$index)"
              :link="action.link"
              :text="action.text"
              @click="handleAction(action, scope.row, scope.$index)"
            >
              {{ action.label }}
            </el-button>
          </slot>
        </template>
      </el-table-column>

      <!-- 空状态插槽 -->
      <template #empty>
        <slot name="empty">
          <el-empty :description="emptyText || '暂无数据'" />
        </slot>
      </template>
    </el-table>

    <!-- 底部操作区域 -->
    <div v-if="slots['table-footer']" class="table-footer oa-table-footer">
      <slot name="table-footer" />
    </div>

    <!-- 分页 -->
    <div v-if="showPagination" class="table-pagination oa-table-footer">
      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :page-sizes="pageSizes"
        :total="total"
        :layout="computedPaginationLayout"
        :background="paginationBackground"
        :small="isMobile || paginationSmall"
        :disabled="paginationDisabled"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </div>

    <!-- 列设置对话框 -->
    <el-dialog v-model="columnSettingVisible" title="列设置" width="500px" append-to-body>
      <el-checkbox-group v-model="visibleColumns">
        <el-checkbox
          v-for="column in columns"
          :key="column.prop || column.type"
          :label="column.prop || column.type"
          :disabled="column.fixed || column.type === 'selection' || column.type === 'index'"
        >
          {{ column.label }}
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="columnSettingVisible = false">取消</el-button>
        <el-button type="primary" @click="handleColumnSettingConfirm">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, watch, nextTick, useAttrs, useSlots } from 'vue'
import { Refresh, Setting } from '@element-plus/icons-vue'
import { useViewport } from '@/composables/useViewport'

const props = defineProps({
  // 表格数据
  data: {
    type: Array,
    default: () => []
  },
  // 列配置
  columns: {
    type: Array,
    default: () => []
  },
  // 加载状态
  loading: {
    type: Boolean,
    default: false
  },
  // 行 key
  rowKey: {
    type: [String, Function],
    default: 'id'
  },
  // 默认排序
  defaultSort: {
    type: Object,
    default: null
  },
  // 表格高度
  height: {
    type: [String, Number],
    default: null
  },
  // 表格最大高度
  maxHeight: {
    type: [String, Number],
    default: null
  },
  // 是否为斑马纹表格
  stripe: {
    type: Boolean,
    default: false
  },
  // 是否带有纵向边框
  border: {
    type: Boolean,
    default: false
  },
  // 表格尺寸
  size: {
    type: String,
    default: 'default',
    validator: (value) => ['large', 'default', 'small'].includes(value)
  },
  // 列的宽度是否自撑开
  fit: {
    type: Boolean,
    default: true
  },
  // 是否显示表头
  showHeader: {
    type: Boolean,
    default: true
  },
  // 是否要高亮当前行
  highlightCurrentRow: {
    type: Boolean,
    default: false
  },
  // 空数据时显示的文本内容
  emptyText: {
    type: String,
    default: '暂无数据'
  },
  // 是否默认展开所有行
  defaultExpandAll: {
    type: Boolean,
    default: false
  },
  // 可以通过该属性设置 Table 目前的展开行
  expandRowKeys: {
    type: Array,
    default: null
  },
  // 默认展开的行
  defaultExpandedRowKeys: {
    type: Array,
    default: () => []
  },
  // 展示树形数据时，树节点的缩进
  indent: {
    type: Number,
    default: 16
  },
  // 是否懒加载子节点数据
  lazy: {
    type: Boolean,
    default: false
  },
  // 加载子节点数据的函数
  load: {
    type: Function,
    default: null
  },
  // 渲染嵌套数据的配置选项
  treeProps: {
    type: Object,
    default: () => ({ children: 'children', hasChildren: 'hasChildren' })
  },
  // 行的 className 的回调方法
  rowClassName: {
    type: [String, Function],
    default: null
  },
  // 行的 style 的回调方法
  rowStyle: {
    type: [Object, Function],
    default: null
  },
  // 单元格的 className 的回调方法
  cellClassName: {
    type: [String, Function],
    default: null
  },
  // 单元格的 style 的回调方法
  cellStyle: {
    type: [Object, Function],
    default: null
  },
  // 表头行的 className 的回调方法
  headerRowClassName: {
    type: [String, Function],
    default: null
  },
  // 表头行的 style 的回调方法
  headerRowStyle: {
    type: [Object, Function],
    default: null
  },
  // 表头单元格的 className 的回调方法
  headerCellClassName: {
    type: [String, Function],
    default: null
  },
  // 表头单元格的 style 的回调方法
  headerCellStyle: {
    type: [Object, Function],
    default: null
  },
  // 合计行第一列的文本
  sumText: {
    type: String,
    default: '合计'
  },
  // 是否在表尾显示合计行
  showSummary: {
    type: Boolean,
    default: false
  },
  // 自定义的合计计算方法
  summaryMethod: {
    type: Function,
    default: null
  },
  // 合并行或列的计算方法
  spanMethod: {
    type: Function,
    default: null
  },
  // 在多选表格中，当仅有部分行被选中时，点击表头的多选框时的行为
  selectOnIndeterminate: {
    type: Boolean,
    default: true
  },
  // 仅对 type=selection 的列有效，类型为 Boolean，为 true 则会在数据更新之后保留之前选中的数据
  reserveSelection: {
    type: Boolean,
    default: false
  },
  // Tooltip 的 effect
  tooltipEffect: {
    type: String,
    default: 'dark'
  },
  // 当内容过长被隐藏时显示 tooltip
  showOverflowTooltip: {
    type: Boolean,
    default: true
  },
  // 表格的宽度是否自撑开
  flexible: {
    type: Boolean,
    default: false
  },
  // 滚动条是否一直显示
  scrollbarAlwaysOn: {
    type: Boolean,
    default: false
  },
  // 是否显示选择列
  showSelection: {
    type: Boolean,
    default: false
  },
  // 选择列宽度
  selectionWidth: {
    type: Number,
    default: 55
  },
  // 仅对 type=selection 的列有效，类型为 Function，Function 的返回值用来决定这一行的 CheckBox 是否可以勾选
  selectable: {
    type: Function,
    default: null
  },
  // 是否显示索引列
  showIndex: {
    type: Boolean,
    default: false
  },
  // 索引列标签
  indexLabel: {
    type: String,
    default: '#'
  },
  // 索引列宽度
  indexWidth: {
    type: Number,
    default: 60
  },
  // 自定义索引计算方法
  indexMethod: {
    type: Function,
    default: null
  },
  // 是否显示操作列
  showActionColumn: {
    type: Boolean,
    default: false
  },
  // 操作列标签
  actionColumnLabel: {
    type: String,
    default: '操作'
  },
  // 操作列宽度
  actionColumnWidth: {
    type: [Number, String],
    default: 'auto'
  },
  // 操作列是否固定
  actionColumnFixed: {
    type: [Boolean, String],
    default: 'right'
  },
  // 操作列对齐方式
  actionColumnAlign: {
    type: String,
    default: 'center'
  },
  // 操作按钮配置
  actions: {
    type: Array,
    default: () => []
  },
  // 是否显示分页
  showPagination: {
    type: Boolean,
    default: true
  },
  // 当前页码
  currentPage: {
    type: Number,
    default: 1
  },
  // 每页显示条目个数
  pageSize: {
    type: Number,
    default: 10
  },
  // 每页显示个数选择器的选项设置
  pageSizes: {
    type: Array,
    default: () => [10, 20, 50, 100]
  },
  // 总条目数
  total: {
    type: Number,
    default: 0
  },
  // 分页布局
  paginationLayout: {
    type: String,
    default: 'total, sizes, prev, pager, next, jumper'
  },
  // 是否为分页按钮添加背景色
  paginationBackground: {
    type: Boolean,
    default: true
  },
  // 是否使用小型分页样式
  paginationSmall: {
    type: Boolean,
    default: false
  },
  // 是否禁用分页
  paginationDisabled: {
    type: Boolean,
    default: false
  },
  // 是否显示工具栏
  showToolbar: {
    type: Boolean,
    default: false
  },
  // 是否显示导出按钮
  showExport: {
    type: Boolean,
    default: false
  },
  // 是否显示刷新按钮
  showRefresh: {
    type: Boolean,
    default: false
  },
  // 是否显示列设置按钮
  showColumnSetting: {
    type: Boolean,
    default: false
  },
  // 容器类名
  containerClass: {
    type: String,
    default: ''
  },
  // 导出文件名
  exportFileName: {
    type: String,
    default: 'table-data'
  },
  // 移动端是否自动切换为卡片视图
  mobileCardMode: {
    type: Boolean,
    default: true
  }
})

const emit = defineEmits([
  'update:currentPage',
  'update:pageSize',
  'select',
  'select-all',
  'selection-change',
  'cell-mouse-enter',
  'cell-mouse-leave',
  'cell-click',
  'cell-dblclick',
  'row-click',
  'row-contextmenu',
  'row-dblclick',
  'header-click',
  'header-contextmenu',
  'sort-change',
  'filter-change',
  'current-change',
  'header-dragend',
  'expand-change',
  'size-change',
  'page-change',
  'refresh',
  'export',
  'action',
  'batch-delete'
])

const attrs = useAttrs()
const slots = useSlots()
const { isMobile } = useViewport()

// 表格引用
const tableRef = ref(null)

// 表格数据
const tableData = computed(() => props.data)

const isInlineActionColumn = (column) => {
  const prop = String(column?.prop || '').toLowerCase()
  const slot = String(column?.slot || '').toLowerCase()
  const label = String(column?.label || '')
  return prop === 'action' || prop === 'actions' || slot === 'action' || slot === 'actions' || label === '操作'
}

const isStatusColumn = (column) => {
  const prop = String(column?.prop || '').toLowerCase()
  const slot = String(column?.slot || '').toLowerCase()
  const label = String(column?.label || '')
  return prop.includes('status') || prop.includes('enabled') || slot.includes('status') || slot.includes('enabled') || label.includes('状态')
}

const visibleColumnsForCards = computed(() =>
  (props.columns || []).filter(
    (col) => !col.hidden && col.show !== false && !['selection', 'index', 'expand'].includes(col.type)
  )
)

const actionInlineColumns = computed(() => visibleColumnsForCards.value.filter(isInlineActionColumn))

const dataColumnsForCards = computed(() =>
  visibleColumnsForCards.value.filter((col) => !isInlineActionColumn(col))
)

const primaryColumn = computed(() => dataColumnsForCards.value[0] || null)

const statusColumn = computed(
  () => dataColumnsForCards.value.slice(1).find(isStatusColumn) || null
)

const detailColumnsForCards = computed(() =>
  dataColumnsForCards.value.filter((col) => col !== primaryColumn.value && col !== statusColumn.value)
)

const shouldRenderMobileCards = computed(
  () => isMobile.value && props.mobileCardMode && dataColumnsForCards.value.length > 0
)

const computedPaginationLayout = computed(() =>
  isMobile.value ? 'prev, pager, next' : props.paginationLayout
)

const formatCardValue = (value) => (value === '' || value == null ? '-' : value)

const getCardRowKey = (row, index) => {
  if (typeof props.rowKey === 'function') return props.rowKey(row)
  if (typeof props.rowKey === 'string' && row && row[props.rowKey] != null) return row[props.rowKey]
  return row?.id ?? index
}

// 当前页码（内部状态）
const internalCurrentPage = ref(props.currentPage)

// 每页条数（内部状态）
const internalPageSize = ref(props.pageSize)

// 选中的行
const selectedRows = ref([])

// 列设置对话框显示状态
const columnSettingVisible = ref(false)

// 可见的列
const visibleColumns = ref([])

// 导出状态
const exporting = ref(false)

// 计算属性：当前页码
const currentPage = computed({
  get: () => props.currentPage || internalCurrentPage.value,
  set: (val) => {
    internalCurrentPage.value = val
    emit('update:currentPage', val)
  }
})

// 计算属性：每页条数
const pageSize = computed({
  get: () => props.pageSize || internalPageSize.value,
  set: (val) => {
    internalPageSize.value = val
    emit('update:pageSize', val)
  }
})

// 计算属性：表格属性（排除已定义的 props）
const tableProps = computed(() => {
  const { data, columns, loading, ...rest } = attrs
  return rest
})

// 计算属性：默认排序（确保不为 null）
const computedDefaultSort = computed(() => {
  return props.defaultSort || undefined
})

// 初始化可见列
watch(
  () => props.columns,
  (columns) => {
    if (columns && columns.length > 0) {
      visibleColumns.value = columns
        .filter((col) => col.show !== false && !col.hidden)
        .map((col) => col.prop || col.type)
    }
  },
  { immediate: true }
)

// 获取列值
const getColumnValue = (row, column) => {
  if (!column.prop) return ''
  const keys = column.prop.split('.')
  let value = row
  for (const key of keys) {
    if (value == null) return ''
    value = value[key]
  }
  return value ?? ''
}

// 处理选择
const handleSelect = (selection, row) => {
  emit('select', selection, row)
}

// 处理全选
const handleSelectAll = (selection) => {
  emit('select-all', selection)
}

// 处理选择变化
const handleSelectionChange = (selection) => {
  selectedRows.value = selection
  emit('selection-change', selection)
}

const isRowSelectable = (row, rowIndex) => {
  if (typeof props.selectable === 'function') {
    return props.selectable(row, rowIndex) !== false
  }
  return true
}

const isRowSelected = (row, rowIndex) => {
  const targetKey = getCardRowKey(row, rowIndex)
  return selectedRows.value.some((item, idx) => item === row || getCardRowKey(item, idx) === targetKey)
}

const toggleMobileRowSelection = (row, rowIndex, checked) => {
  if (!isRowSelectable(row, rowIndex)) return
  const targetKey = getCardRowKey(row, rowIndex)
  const next = selectedRows.value.filter(
    (item, idx) => item !== row && getCardRowKey(item, idx) !== targetKey
  )
  if (checked) {
    next.push(row)
  }
  selectedRows.value = next
  emit('select', next, row)
  emit('selection-change', next)
}

// 处理单元格鼠标进入
const handleCellMouseEnter = (row, column, cell, event) => {
  emit('cell-mouse-enter', row, column, cell, event)
}

// 处理单元格鼠标离开
const handleCellMouseLeave = (row, column, cell, event) => {
  emit('cell-mouse-leave', row, column, cell, event)
}

// 处理单元格点击
const handleCellClick = (row, column, cell, event) => {
  emit('cell-click', row, column, cell, event)
}

// 处理单元格双击
const handleCellDblclick = (row, column, cell, event) => {
  emit('cell-dblclick', row, column, cell, event)
}

// 处理行点击
const handleRowClick = (row, column, event) => {
  emit('row-click', row, column, event)
}

// 处理行右键
const handleRowContextmenu = (row, column, event) => {
  emit('row-contextmenu', row, column, event)
}

// 处理行双击
const handleRowDblclick = (row, column, event) => {
  emit('row-dblclick', row, column, event)
}

// 处理表头点击
const handleHeaderClick = (column, event) => {
  emit('header-click', column, event)
}

// 处理表头右键
const handleHeaderContextmenu = (column, event) => {
  emit('header-contextmenu', column, event)
}

// 处理排序变化
const handleSortChange = ({ column, prop, order }) => {
  emit('sort-change', { column, prop, order })
}

// 处理筛选变化
const handleFilterChange = (filters) => {
  emit('filter-change', filters)
}

// 处理当前行变化
const handleCurrentChange = (currentRow, oldCurrentRow) => {
  emit('current-change', currentRow, oldCurrentRow)
}

// 处理表头拖拽结束
const handleHeaderDragend = (newWidth, oldWidth, column, event) => {
  emit('header-dragend', newWidth, oldWidth, column, event)
}

// 处理展开变化
const handleExpandChange = (row, expandedRows) => {
  emit('expand-change', row, expandedRows)
}

// 处理每页条数变化
const handleSizeChange = (val) => {
  pageSize.value = val
  emit('size-change', val)
  emit('page-change', 1)
  currentPage.value = 1
}

// 处理页码变化
const handlePageChange = (val) => {
  currentPage.value = val
  emit('page-change', val)
}

// 处理刷新
const handleRefresh = () => {
  emit('refresh')
}

// 处理导出
const handleExport = async () => {
  exporting.value = true
  try {
    await emit('export', tableData.value, props.exportFileName)
  } finally {
    exporting.value = false
  }
}

// 处理操作按钮点击
const handleAction = (action, row, index) => {
  if (action.handler) {
    action.handler(row, index)
  }
  emit('action', action, row, index)
}

// 处理批量删除
const handleBatchDelete = () => {
  emit('batch-delete', selectedRows.value)
}

// 处理列设置确认
const handleColumnSettingConfirm = () => {
  // 更新列的显示状态
  props.columns.forEach((column) => {
    const key = column.prop || column.type
    column.show = visibleColumns.value.includes(key)
    column.hidden = !visibleColumns.value.includes(key)
  })
  columnSettingVisible.value = false
}

// 暴露方法
defineExpose({
  // 表格实例
  tableRef,
  // 清除选择
  clearSelection: () => {
    if (shouldRenderMobileCards.value) {
      selectedRows.value = []
      emit('selection-change', [])
      return
    }
    tableRef.value?.clearSelection()
  },
  // 切换某行的选中状态
  toggleRowSelection: (row, selected) => {
    if (shouldRenderMobileCards.value) {
      const idx = tableData.value.indexOf(row)
      const isSelected = isRowSelected(row, idx)
      const nextChecked = selected === undefined ? !isSelected : Boolean(selected)
      toggleMobileRowSelection(row, idx >= 0 ? idx : 0, nextChecked)
      return
    }
    tableRef.value?.toggleRowSelection(row, selected)
  },
  // 切换全选
  toggleAllSelection: () => {
    if (shouldRenderMobileCards.value) {
      const selectableRows = tableData.value.filter((row, idx) => isRowSelectable(row, idx))
      const allSelected =
        selectableRows.length > 0 &&
        selectableRows.every((row, idx) => isRowSelected(row, idx))
      selectedRows.value = allSelected ? [] : [...selectableRows]
      emit('select-all', selectedRows.value)
      emit('selection-change', selectedRows.value)
      return
    }
    tableRef.value?.toggleAllSelection()
  },
  // 设置当前行
  setCurrentRow: (row) => {
    tableRef.value?.setCurrentRow(row)
  },
  // 清除排序
  clearSort: () => {
    tableRef.value?.clearSort()
  },
  // 清除筛选
  clearFilter: (columnKeys) => {
    tableRef.value?.clearFilter(columnKeys)
  },
  // 对某列进行排序
  doLayout: () => {
    tableRef.value?.doLayout()
  },
  // 手动对表格进行布局
  scrollTo: (options) => {
    tableRef.value?.scrollTo(options)
  },
  // 滚动到指定位置
  setScrollTop: (top) => {
    tableRef.value?.setScrollTop(top)
  },
  // 设置垂直滚动位置
  setScrollLeft: (left) => {
    tableRef.value?.setScrollLeft(left)
  },
  // 获取选中行
  getSelectedRows: () => selectedRows.value,
  // 获取当前行
  getCurrentRow: () => {
    return tableRef.value?.getCurrentRow()
  }
})
</script>

<style scoped lang="scss">
.base-table-container {
  width: 100%;

  .table-toolbar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 16px;
    padding: 12px;
    background-color: var(--el-bg-color-page);
    border-radius: 4px;

    .toolbar-left {
      display: flex;
      gap: 8px;
    }

    .toolbar-right {
      display: flex;
      gap: 8px;
    }
  }

  .table-footer {
    margin-top: 16px;
    padding: 12px 0;
  }

  .table-pagination {
    margin-top: 16px;
    display: flex;
    justify-content: flex-start;
    padding-bottom: 20px;
  }

  /* 通用样式优化 */
  .el-table {
    --el-table-border-color: #e4e7ed;
    --el-table-header-bg-color: #f5f7fa;
  }

  .el-table th {
    background-color: var(--el-table-header-bg-color);
    font-weight: 600;
    color: #303133;
  }
}

// 响应式设计
@media (max-width: 768px) {
  .base-table-container {
    .table-toolbar {
      flex-direction: column;
      align-items: stretch;
      gap: var(--oa-spacing-sm);
      margin-bottom: var(--oa-spacing-sm);
      padding: var(--oa-spacing-sm);

      .toolbar-left,
      .toolbar-right {
        flex-wrap: wrap;
        justify-content: flex-start;
      }

      :deep(.el-button) {
        min-height: 44px;
        margin-left: 0;
      }
    }

    .base-table-mobile-cards {
      display: grid;
      gap: 10px;
    }

    .base-table-mobile-card {
      padding: 12px;
      background: var(--oa-bg-card);
      border: 1px solid var(--oa-border-light);
      border-radius: var(--oa-border-radius-base);
      box-shadow: var(--oa-shadow-sm);
    }

    .base-table-mobile-card__header {
      display: grid;
      grid-template-columns: auto minmax(0, 1fr) auto;
      gap: 8px;
      align-items: start;
    }

    .base-table-mobile-card__checkbox {
      min-width: 44px;
      min-height: 44px;
      margin: -10px 0 -10px -10px;
      display: inline-flex;
      align-items: center;
      justify-content: center;
    }

    .base-table-mobile-card__title {
      grid-column: auto;
      font-size: var(--oa-font-size-base);
      font-weight: var(--oa-font-weight-medium);
      color: var(--oa-text-primary);
      line-height: 1.45;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .base-table-mobile-card__header:not(:has(.base-table-mobile-card__checkbox)) {
      grid-template-columns: minmax(0, 1fr) auto;
    }

    .base-table-mobile-card__status {
      flex-shrink: 0;
    }

    .base-table-mobile-card__details {
      display: grid;
      grid-template-columns: minmax(76px, 34%) minmax(0, 1fr);
      gap: 6px 10px;
      margin: 10px 0 0;
      padding-top: 10px;
      border-top: 1px solid var(--oa-border-lighter);
      font-size: var(--oa-font-size-sm);

      dt {
        color: var(--oa-text-secondary);
        margin: 0;
      }

      dd {
        color: var(--oa-text-regular);
        margin: 0;
        min-width: 0;
        overflow-wrap: anywhere;
      }
    }

    .base-table-mobile-card__actions {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
      margin-top: 10px;
      padding-top: 10px;
      border-top: 1px solid var(--oa-border-lighter);

      :deep(.el-button) {
        flex: 1 1 auto;
        min-height: 44px;
        margin-left: 0;
      }
    }

    .table-pagination {
      margin-top: var(--oa-spacing-sm);
      padding-bottom: var(--oa-spacing-sm);
      justify-content: center;
      overflow-x: auto;

      :deep(.el-pagination) {
        .el-pagination__sizes,
        .el-pagination__jump {
          display: none;
        }
      }
    }
  }
}
</style>
