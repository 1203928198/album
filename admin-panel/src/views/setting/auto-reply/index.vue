<template>
	<div class="auto-reply">
		<div class="message">
			<el-input style="width: 410px;" type="textarea" v-model="message" placeholder="请输入常用的回复消息"></el-input>
		</div>
		<div class="add-button">
			<el-button @click="addMessage" type="primary">添加</el-button>
      <el-button @click="refreshList" style="margin-left: 10px;">刷新</el-button>
		</div>
		<div class="message-list">
      <div class="list-header">
        <div class="header-content">回复内容</div>
        <div class="header-status">状态</div>
        <div class="header-operate">操作</div>
      </div>
			<div class="message-item" v-for="item in messageArray" :key="item.id">
				<div class="content">
					<div class="point"></div>
					<div class="text content-text">{{item.content}}</div>
          <div class="text status-text" :class="{ 'topped': item.isTop }">
            {{item.isTop ? '已置顶' : '未置顶'}}
          </div>
        </div>
				<div class="operate">
          <div class="top" @click="setTop(item)" style="margin-right: 12px;">
<!--            <el-icon size="16" :color="item.isTop ? '#409EFF' : '#909399'">
              <Top />
            </el-icon>-->
            <span style="margin-left: 4px; font-size: 12px;">
                {{ item.isTop ? '取消置顶' : '置顶' }}
            </span>
          </div>
					<div class="edit" @click="edit(item)" style="margin-right: 12px;">
						<el-icon size="16">
							<Edit />
						</el-icon>
					</div>
					<div class="delete" @click="deleteMessage(item)">
						<el-icon size="16">
							<Delete />
						</el-icon>
					</div>
				</div>
			</div>
		</div>
		<el-dialog width="25%" align-center class="edit-message" v-model="editInputVisible" title="更改内容">
			<el-input v-model="editMessage.content" ref="editInputRef"></el-input>
			<template #footer>
				<div class="dialog-footer">
					<el-button @click="editInputVisible = false">取消</el-button>
					<el-button type="primary" @click="update">
						确认
					</el-button>
				</div>
			</template>
		</el-dialog>
	</div>
</template>

<script setup>
import {
  ref,
  computed, onMounted
} from 'vue';
import {
  addAdminReply,
  deleteAdminReply,
  deleteRole,
  getAdminReplyList,
  setttingTopAdminReply,
  updateAdminReply
} from "@/api";
import {ElMessage, ElMessageBox} from "element-plus";

	const message = ref("")
	const editMessage = ref({})
	const messageArray = ref([])
	const editInputVisible = ref(false)
	const editInputRef = ref(null)
  //查询列表
  const fetchMessageList = () => {
    getAdminReplyList({
      page: 1,
      limit: 100,
    }).then(res => {
      if(res.data && res.data.code === 200){
        // 修正数据赋值逻辑，处理列表数据
        messageArray.value = res.data.data.items || res.data.data;
      }
    }).catch(error => {
      console.error('获取自动回复列表失败:', error);
    })
  }

// 置顶功能
const setTop = (item) => {
  console.log('置顶功能:', item)
  // 根据当前状态决定是置顶还是取消置顶
  const topStatus = item.isTop ? 0 : 1;
  setttingTopAdminReply(item.id, topStatus).then(res => {
    if(res.data && res.data.code === 200) {
      // 置顶成功后刷新列表
      fetchMessageList();
      ElMessage.success(item.isTop ? '取消置顶成功' : '置顶成功');
    } else {
      ElMessage.error(item.isTop ? '取消置顶失败' : '置顶失败');
    }
  }).catch(error => {
    console.error('设置置顶失败:', error);
    ElMessage.error(item.isTop ? '取消置顶失败' : '置顶失败');
  });
}
//刷新方法
  const refreshList = () => {
    fetchMessageList()
  }

	const addMessage = () => {
    if(message.value) {
      // 调用后端API添加自动回复消息
      addAdminReply({
        content: message.value
      }).then(res => {
        if(res.data && res.data.code === 200) {
          // 添加成功后，刷新列表以获取最新的数据
          ElMessage.success('添加成功')
          fetchMessageList()
          message.value = ""
        }
      }).catch(error => {
        ElMessage.error('添加自动回复消息失败')
      })
    }
	}

	const edit = (item) => {
    editInputVisible.value = true
    // 直接复制对象属性，确保数据完整
    editMessage.value = {
      id: item.id,
      content: item.content,
      isTop: item.isTop
    }
	}

	const update = () => {
		editInputVisible.value = false
    updateAdminReply({
      id: editMessage.value.id,
      content: editMessage.value.content
    }).then(res => {
      if(res.data && res.data.code === 200) {
        ElMessage.success('修改成功')
        // 更新成功后，刷新列表以获取最新的数据
        fetchMessageList()
      }
    }).catch(error => {
      ElMessage.error('修改失败')
    })
	}
	
	const deleteMessage = (row)=> {
    ElMessageBox.confirm(
        `确定要删除自动回复 ${row.content} 吗？`,
        '警告',
        {
          confirmButtonText: '确定',
          cancelButtonText: '取消',
          type: 'warning'
        }
    ).then(() => {
      deleteAdminReply(row.id).then(() => {
        ElMessage.success('自动回复删除成功')
        fetchMessageList()
      }).catch(error => {
        ElMessage.error('删除失败: ' + error.message)
      })
    }).catch(() => {
      ElMessage.error('删除失败')
    })

	}

  // 组件挂载时初始化数据
  onMounted(() => {
    fetchMessageList()
  })
</script>

<style lang="scss" scoped>
	.auto-reply {
		.add-button {
			margin-top: 10px;
		}

		.message-list {
      .list-header {
        display: flex;
        padding: 10px 22px;
        background-color: #f5f7fa;
        font-weight: 500;
        border-bottom: 1px solid #ebeef5;
        margin-top: 20px;

        .header-content {
          flex: 1;
          margin-left: 70px;
        }

        .header-status {
          width: 100px;
          margin-right: 60px;
        }

        .header-operate {
          width: 120px;
        }
      }
			.message-item {
				display: flex;
				align-items: center;
				padding: 10px 22px;

				.content {
					display: flex;
					align-items: center;
					width: 90%;

					.point {
						width: 6px;
						height: 6px;
						border-radius: 50%;
						background-color: darkgray;
						margin-right: 6px;
					}
          .content-text {
            flex: 1;
            margin-left: 16px;
          }

          .status-text {
            width: 100px;
            margin-right: 70px;
            &.topped {
              color: #67C23A; // Element Plus 的成功色
            }
          }
				}

				.operate {
					display: flex;
          align-items: center;
          width: 120px; // 添加这行，与表头操作列宽度一致

          .top, .edit, .delete {
            &:hover {
              cursor: pointer;
              color: rgb(64, 158, 255);
            }
          }
				}
			}
		}
	}
</style>