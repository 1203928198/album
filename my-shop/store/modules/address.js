const address = {
	namespaced: true,
	state: {
		addressList: [],
	},

	mutations: {
		SET_ADDRESS_LIST(state, list) {
			state.addressList = list
		},
		ADD_ADDRESS(state, address) {
			state.addressList.unshift(address)
		},
		UPDATE_ADDRESS(state, address) {
			const index = state.addressList.findIndex(item => item.id === address.id)
			if (index !== -1) {
				state.addressList.splice(index, 1, address)
			}
		},
		DELETE_ADDRESS(state, id) {
			state.addressList = state.addressList.filter(item => item.id !== id)
		},
		SET_DEFAULT_ADDRESS(state, id) {
			state.addressList.forEach(item => {
				item.isDefault = item.id === id
			})
		}
	},

	actions: {
		// 获取地址列表
		async getAddressList({
			commit
		}, context) {
			try {
				// 支持传入 addressType 参数过滤地址类型
				// context 可以是 vue实例 或 { vue, addressType } 对象
				let vue = context;
				let addressType = null;
				if (context && typeof context === 'object' && context.addressType !== undefined) {
					vue = context.vue || context;
					addressType = context.addressType;
				}

				const $get = vue?.$get || this._vm.$get;
				const params = {};
				if (addressType !== null && addressType !== undefined) {
					params.addressType = addressType;
				}
				const res = await $get('/address/list', params, {
					showLoading: false
				});

				if (res && res.code === 200 && res.data) {
					// 转换后端数据格式为前端统一格式
					const addressList = res.data.map(item => ({
						id: item.id,
						name: item.name,
						mobile: item.mobile || item.phone,
						// ✅ 统一使用region数组格式
						region: [item.province || '', item.city || '', item.area || ''],
						address: item.address || '',
						isDefault: item.isDefault === true || item.isDefault === 1,
						// ✅ 保留原始字段，供需要直接访问的组件使用
						province: item.province || '',
						city: item.city || '',
						area: item.area || ''
					}))
					commit('SET_ADDRESS_LIST', addressList)
					return addressList
				} else {
					throw new Error(res?.message || '获取地址列表失败')
				}
			} catch (e) {
				console.error('[地址Store] 获取地址列表失败:', e)
				throw e
			}
		},

		// 添加地址
		async addAddress({
			commit
		}, {address, context}) {
			try {
				// ✅ 修复：使用封装的$post方法
				const $post = context?.$post || this._vm.$post;

				// ✅ 防护：确保region数组存在，否则使用原始字段
				const region = address.region || [address.province, address.city, address.area];

				const res = await $post('/address/save', {
					name: address.name,
					mobile: address.mobile,
					phone: address.mobile,
					province: region[0] || '',
					city: region[1] || '',
					area: region[2] || '',
					address: address.address,
					isDefault: address.isDefault,
					addressType: address.addressType !== undefined ? address.addressType : 0
				});

				if (res && res.code === 200) {
					const newAddress = {
						id: res.data,
						...address,
						// ✅ 保留原始字段
						province: region[0] || '',
						city: region[1] || '',
						area: region[2] || '',
						addressType: address.addressType !== undefined ? address.addressType : 0
					}
					commit('ADD_ADDRESS', newAddress)
					return newAddress
				} else {
					throw new Error(res?.message || '添加地址失败')
				}
			} catch (e) {
				console.error('[地址Store] 添加地址失败:', e)
				throw e
			}
		},

		// 更新地址
		async updateAddress({
			commit
		}, {address, context}) {
			try {
				// ✅ 修复：使用封装的$post方法
				const $post = context?.$post || this._vm.$post;

				// ✅ 防护：确保region数组存在，否则使用原始字段
				const region = address.region || [address.province, address.city, address.area];

				const res = await $post('/address/save', {
					id: address.id,
					name: address.name,
					mobile: address.mobile,
					phone: address.mobile,
					province: region[0] || address.province || '',
					city: region[1] || address.city || '',
					area: region[2] || address.area || '',
					address: address.address,
					isDefault: address.isDefault,
					addressType: address.addressType !== undefined ? address.addressType : 0
				});

				if (res && res.code === 200) {
					const updatedAddress = {
						...address,
						// ✅ 保留原始字段
						province: region[0] || address.province || '',
						city: region[1] || address.city || '',
						area: region[2] || address.area || ''
					}
					commit('UPDATE_ADDRESS', updatedAddress)
					return updatedAddress
				} else {
					throw new Error(res?.message || '更新地址失败')
				}
			} catch (e) {
				console.error('[地址Store] 更新地址失败:', e)
				throw e
			}
		},

		// 删除地址
		async deleteAddress({
			commit
		}, {id, context}) {
			try {
				console.log('[地址Store] 删除地址 - 接收到的id:', id, '类型:', typeof id);

				// ✅ 修复：使用封装的$post方法，自动使用正确的Content-Type
				const $post = context?.$post || this._vm.$post;

				console.log('[地址Store] 删除地址 - 准备发送请求，payload:', {id: id});

				const res = await $post('/address/delete', {
					id: id
				});

				console.log('[地址Store] 删除地址 - 后端响应:', res);

				if (res && res.code === 200) {
					commit('DELETE_ADDRESS', id)
					return true
				} else {
					throw new Error(res?.message || '删除地址失败')
				}
			} catch (e) {
				console.error('[地址Store] 删除地址失败:', e)
				throw e
			}
		},

		// 设置默认地址
		async setDefaultAddress({
			commit
		}, {id, context}) {
			try {
				// ✅ 修复：使用封装的$post方法
				const $post = context?.$post || this._vm.$post;
				const res = await $post('/address/set-default', {
					id: id
				});

				if (res && res.code === 200) {
					commit('SET_DEFAULT_ADDRESS', id)
					return true
				} else {
					throw new Error(res?.message || '设置默认地址失败')
				}
			} catch (e) {
				console.error('[地址Store] 设置默认地址失败:', e)
				throw e
			}
		}
	},

	getters: {
		defaultAddress: state => {
			return state.addressList.find(item => item.isDefault) ||
				(state.addressList.length > 0 ? state.addressList[0] : null)
		}
	}
}

export default address
