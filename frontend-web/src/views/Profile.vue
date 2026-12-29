<template>
  <div class="container">
    <div v-if="!userStore.isLoggedIn" class="empty-box">
      <p>登录后管理您的领养申请、公益订单、每日签到与消息通知</p>
      <router-link :to="'/login?redirect=/profile'" class="btn btn-primary">立即登录</router-link>
    </div>

    <div v-else class="profile-grid">
      <aside class="card side-card">
        <div class="u-big">
          <img v-if="userStore.user?.avatar" :src="userStore.user.avatar" class="u-big-img" :alt="userStore.user?.nickname" @error="(e) => e.target.style.display='none'" />
          <span v-else>{{ (userStore.user?.nickname || '爪').slice(0, 1) }}</span>
        </div>
        <h2 style="margin:10px 0 4px">{{ userStore.user?.nickname }}</h2>
        <div class="muted" style="font-size:13px">{{ userStore.user?.city || '未设置城市' }} · 积分 <strong class="num">{{ signInfo?.points ?? userStore.user?.points ?? 0 }}</strong></div>

        <div class="side-stats">
          <router-link to="/profile?tab=adoptions" class="ss-item"><strong class="num">{{ adoptions.length }}</strong><span>我的领养</span></router-link>
          <router-link :to="`/users/${uid}/follows?type=following`" class="ss-item"><strong class="num">{{ counts.following }}</strong><span>我的关注</span></router-link>
          <router-link :to="`/users/${uid}`" class="ss-item"><strong class="num">{{ counts.posts }}</strong><span>我的动态</span></router-link>
          <router-link to="/profile?tab=sign" class="ss-item"><strong class="num">{{ signInfo?.points ?? 0 }}</strong><span>我的积分</span></router-link>
        </div>

        <div class="sign-mini">
          <div style="flex:1;text-align:left">
            <div style="font-weight:700;font-size:13px">📅 每日签到</div>
            <div class="muted" style="font-size:12px;margin-top:2px">
              {{ signInfo?.signedToday ? `今日已签到 · 连续 ${signInfo.continuousDays} 天` : `已连续签到 ${signInfo?.continuousDays || 0} 天` }}
            </div>
          </div>
          <button class="btn btn-primary btn-sm" :disabled="signInfo?.signedToday || signing" @click="onSign">
            {{ signInfo?.signedToday ? '已签到' : (signing ? '签到中...' : '去签到') }}
          </button>
        </div>

        <div class="side-nav">
          <button v-for="t in tabs" :key="t.k" :class="{ active: tab === t.k }" @click="switchTab(t.k)">
            <span>{{ t.l }}</span>
            <span v-if="t.k === 'messages' && unread > 0" class="red-badge">{{ unread > 99 ? '99+' : unread }}</span>
            <span v-else-if="t.k === 'adoptions' && unreadByType.ADOPTION > 0" class="red-dot" :title="`有 ${unreadByType.ADOPTION} 条领养/送养新通知`"></span>
            <span v-else-if="t.k === 'orders' && unreadByType.ORDER > 0" class="red-dot" :title="`有 ${unreadByType.ORDER} 条订单新通知`"></span>
          </button>
          <router-link to="/my-pets" class="side-link">🐾 我的发布</router-link>
          <router-link to="/supplies/orders" class="side-link">🛍️ 宠物用品订单</router-link>
          <router-link :to="`/users/${uid}`" class="side-link">🏠 我的主页</router-link>
          <router-link :to="`/users/${uid}/follows?type=following`" class="side-link">🧡 我的关注 / 粉丝</router-link>
          <button class="side-link" @click="openNotice">📜 领养须知</button>
          <button class="danger" @click="onLogout">退出登录</button>
        </div>
      </aside>

      <section class="card main-panel">
        <!-- 我的领养申请 -->
        <template v-if="tab === 'adoptions'">
          <h3 style="margin-top:0">我的领养申请</h3>
          <div v-if="adoptions.length" class="row-list">
            <div v-for="a in adoptions" :key="a.application.id" class="item-box">
              <div class="banner" :class="a.application.status === 1 ? 'green' : a.application.status === 2 ? 'red' : a.application.status === 3 ? 'gray' : 'orange'">
                {{ { 0: '⏳ 审核中 · 预计 1–2 个工作日内完成', 1: '🎉 恭喜，您的领养申请已通过', 2: '✕ 很遗憾，本次申请未通过', 3: '已撤回本次领养申请' }[a.application.status] || '已取消' }}
              </div>
              <div class="order-top" style="margin-top:12px">
                <div style="display:flex;align-items:center;gap:12px">
                  <img :src="a.petCover || '/static/pet/orange.jpg'" class="a-pic" alt="" />
                  <div>
                    <strong style="font-size:15px">{{ a.petName }}</strong>
                    <div class="muted" style="font-size:12px">单号：{{ a.application.appNo }}</div>
                    <div class="muted" style="font-size:12px">提交时间：{{ fmt(a.application.createTime) }}</div>
                  </div>
                </div>
                <span class="tag" :class="a.application.status === 1 ? 'tag-green' : a.application.status === 2 ? 'tag-red' : a.application.status === 3 ? '' : 'tag-orange'">
                  {{ { 0: '审核中', 1: '已通过', 2: '已驳回', 3: '已取消' }[a.application.status] }}
                </span>
              </div>

              <div class="timeline">
                <div class="tl-step done"><span>✓</span><div><strong>提交领养申请</strong><small>已提交基础资料与问卷</small></div></div>
                <div class="tl-step" :class="a.application.status === 0 ? 'curr' : 'done'">
                  <span>{{ a.application.status === 0 ? '●' : '✓' }}</span>
                  <div><strong>救助站审核资料</strong><small>{{ a.application.status === 2 ? a.application.rejectReason : (a.shelterName || '救助站审核') }}</small></div>
                </div>
                <div class="tl-step" :class="a.application.status === 1 ? 'done' : ''">
                  <span>{{ a.application.status === 1 ? '✓' : '·' }}</span>
                  <div><strong>线下探访与接宠回家</strong><small>完成签约后即可接毛孩子回家</small></div>
                </div>
              </div>

              <div style="margin-top:10px;display:flex;gap:8px;flex-wrap:wrap">
                <button class="btn btn-soft btn-sm" @click="toggleTimeline(a.application.id)">
                  {{ timelines[a.application.id] ? '收起详细进度' : '查看真实进度' }}
                </button>
                <button v-if="a.application.status === 0" class="btn btn-outline btn-sm" @click="onCancelAdoption(a.application.id)">取消申请</button>
              </div>
              <div v-if="timelines[a.application.id]" class="timeline" style="margin-top:10px">
                <div v-for="tn in timelines[a.application.id]" :key="tn.id" class="tl-step done">
                  <span>✓</span>
                  <div><strong>{{ tn.node }}</strong><small>{{ tn.remark }} · {{ fmt(tn.createTime) }}</small></div>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="empty-box">暂无领养申请</div>
        </template>

        <!-- 我的公益订单 -->
        <template v-else-if="tab === 'orders'">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px">
            <h3 style="margin:0">我的公益订单</h3>
            <div class="ord-tabs">
              <button
                v-for="t in orderTabs"
                :key="String(t.v)"
                class="ord-tab"
                :class="{ active: orderStatus === t.v }"
                @click="switchOrderStatus(t.v)"
              >{{ t.l }}</button>
            </div>
          </div>
          <div v-if="orders.length" class="row-list" style="margin-top:14px">
            <div v-for="o in orders" :key="o.orderNo" class="item-box">
              <div class="item-top">
                <span class="muted" style="font-size:12px">订单号：{{ o.orderNo }}</span>
                <span class="tag" :class="o.statusName === 'DONE' || o.statusName === 'SHIPPED' ? 'tag-green' : o.statusName === 'FAILED' ? 'tag-red' : o.statusName === 'CANCELLED' ? '' : 'tag-orange'">
                  {{ orderSt[o.statusName] || o.statusName }}
                </span>
              </div>
              <div class="order-body">
                <img :src="o.cover || '/static/prod/food.jpg'" class="o-pic" alt="" />
                <div style="flex:1;min-width:0">
                  <strong>{{ o.productName || '公益物资' }}</strong>
                  <div class="muted" style="font-size:12px;margin:3px 0">数量：1 · 每人限购 1 份</div>
                  <div class="num" style="color:var(--color-primary);font-weight:700">实付 ¥{{ Number(o.order?.amount || 0).toFixed(2) }}</div>
                </div>
                <div style="display:flex;gap:6px;flex-wrap:wrap">
                  <button v-if="o.statusName === 'WAIT_PAY'" class="btn btn-primary btn-sm" :disabled="actingOrderNo === o.orderNo" @click="onPayOrder(o.orderNo)">
                    {{ actingOrderNo === o.orderNo ? '处理中...' : '立即支付' }}
                  </button>
                  <button v-if="o.statusName === 'WAIT_PAY' || o.statusName === 'PENDING_SHIP'" class="btn btn-outline btn-sm" :disabled="actingOrderNo === o.orderNo" @click="onCancelOrder(o.orderNo)">
                    {{ actingOrderNo === o.orderNo ? '处理中...' : '取消' }}
                  </button>
                  <button v-if="o.statusName === 'SHIPPED'" class="btn btn-green btn-sm" :disabled="actingOrderNo === o.orderNo" @click="onConfirm(o.orderNo)">
                    {{ actingOrderNo === o.orderNo ? '处理中...' : '确认收货' }}
                  </button>
                </div>
              </div>
              <div v-if="o.order?.logisticsNo" class="log-strip">🚚 物流信息：{{ o.order.logisticsCompany }} {{ o.order.logisticsNo }}</div>
              <div class="muted" style="font-size:12px;margin-top:6px">下单时间：{{ fmt(o.order?.createTime) }}</div>
            </div>
          </div>
          <div v-else class="empty-box" style="margin-top:14px">{{ orderStatus ? '该状态下暂无公益订单' : '暂无公益订单' }}</div>
          <div v-if="orderPages > 1" class="pager-bar">
            <button class="btn btn-outline btn-sm" :disabled="orderPage <= 1" @click="loadOrders(orderPage - 1)">上一页</button>
            <span class="muted" style="font-size:13px">{{ orderPage }} / {{ orderPages }}</span>
            <button class="btn btn-outline btn-sm" :disabled="orderPage >= orderPages" @click="loadOrders(orderPage + 1)">下一页</button>
          </div>
        </template>

        <!-- 消息中心 -->
        <template v-else-if="tab === 'messages'">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <h3 style="margin:0">消息中心 <span v-if="unread > 0" class="muted" style="font-size:13px;font-weight:400">（{{ unread }} 条未读）</span></h3>
            <button class="btn btn-soft btn-sm" @click="onReadAll">全部已读</button>
          </div>
          <div class="msg-cats">
            <button type="button" class="mc-item" :class="{ active: msgType === '' }" @click="filterMessages('')">
              <span class="mc-ic orange">📬<span v-if="unread > 0" class="mc-badge">{{ unread > 99 ? '99+' : unread }}</span></span>
              <small>全部消息</small>
            </button>
            <button type="button" class="mc-item" :class="{ active: msgType === 'ADOPTION' }" @click="filterMessages('ADOPTION')">
              <span class="mc-ic green">🐾<span v-if="unreadByType.ADOPTION > 0" class="mc-badge">{{ unreadByType.ADOPTION > 99 ? '99+' : unreadByType.ADOPTION }}</span></span>
              <small>领养通知</small>
            </button>
            <button type="button" class="mc-item" :class="{ active: msgType === 'ORDER' }" @click="filterMessages('ORDER')">
              <span class="mc-ic orange">🎁<span v-if="unreadByType.ORDER > 0" class="mc-badge">{{ unreadByType.ORDER > 99 ? '99+' : unreadByType.ORDER }}</span></span>
              <small>订单通知</small>
            </button>
            <button type="button" class="mc-item" :class="{ active: msgType === 'INTERACT' }" @click="filterMessages('INTERACT')">
              <span class="mc-ic green">💬<span v-if="unreadByType.INTERACT > 0" class="mc-badge">{{ unreadByType.INTERACT > 99 ? '99+' : unreadByType.INTERACT }}</span></span>
              <small>互动消息</small>
            </button>
            <button type="button" class="mc-item" :class="{ active: msgType === 'SYSTEM' }" @click="filterMessages('SYSTEM')">
              <span class="mc-ic orange">📢<span v-if="unreadByType.SYSTEM > 0" class="mc-badge">{{ unreadByType.SYSTEM > 99 ? '99+' : unreadByType.SYSTEM }}</span></span>
              <small>系统通知</small>
            </button>
          </div>
          <div v-if="messages.length" class="row-list">
            <div
              v-for="m in messages"
              :key="m.id"
              class="item-box msg-row"
              :class="{ unread: !m.isRead }"
              :title="m.isRead ? '' : '点击标为已读'"
              @click="onReadOne(m)"
            >
              <span class="m-ic" :class="m.type === 'ORDER' ? 'green' : 'orange'">{{ m.type === 'ORDER' ? '🎁' : m.type === 'ADOPTION' ? '🐾' : '📢' }}</span>
              <div style="flex:1;min-width:0">
                <div class="item-top">
                  <strong>{{ m.title }} <span v-if="!m.isRead" class="unread-dot"></span></strong>
                  <span class="muted" style="font-size:12px">{{ fmt(m.createTime) }}</span>
                </div>
                <div class="secondary" style="font-size:13px;line-height:1.6">{{ m.content }}</div>
              </div>
            </div>
          </div>
          <div v-else class="empty-box" style="margin-top:12px">暂无消息</div>
          <div v-if="msgPages > 1" class="pager-bar">
            <button class="btn btn-outline btn-sm" :disabled="msgPage <= 1" @click="loadMessages(msgPage - 1)">上一页</button>
            <span class="muted" style="font-size:13px">{{ msgPage }} / {{ msgPages }}</span>
            <button class="btn btn-outline btn-sm" :disabled="msgPage >= msgPages" @click="loadMessages(msgPage + 1)">下一页</button>
          </div>
        </template>

        <!-- 每日签到 -->
        <template v-else-if="tab === 'sign'">
          <div class="sign-hero">
            <div class="big-days">已连续签到 <span class="num">{{ signInfo?.continuousDays || 0 }}</span> 天</div>
            <div class="muted" style="font-size:13px;margin-bottom:14px">当前积分：<strong class="num">{{ signInfo?.points || 0 }}</strong> · 坚持签到助力流浪动物公益能量</div>
            <button class="btn btn-primary" :disabled="signInfo?.signedToday || signing" @click="onSign">
              {{ signInfo?.signedToday ? '✓ 今日已签到' : (signing ? '签到中...' : '今日立即签到 · 领积分') }}
            </button>
            <div class="milestones">
              <div v-for="m in [3, 7, 14, 21]" :key="m" class="ms-item" :class="{ done: (signInfo?.continuousDays || 0) >= m }">
                <span>{{ (signInfo?.continuousDays || 0) >= m ? '✓' : '·' }}</span>
                <small>连签 {{ m }} 天</small>
              </div>
            </div>
          </div>

          <div class="calendar">
            <div class="cal-top">
              <strong>📅 {{ year }} 年 {{ month }} 月</strong>
              <span class="muted" style="font-size:12px">本月已签 {{ signInfo?.monthSignedDays?.length || 0 }} 天</span>
            </div>
            <div class="cal-head"><span v-for="w in ['一','二','三','四','五','六','日']" :key="w">{{ w }}</span></div>
            <div class="cal-grid">
              <span v-for="b in leadingBlanks" :key="'b' + b"></span>
              <span
                v-for="d in daysInMonth"
                :key="d"
                class="cal-day"
                :class="{ signed: signedSet.has(d), today: d === todayDate }"
              >{{ d }}</span>
            </div>
          </div>
        </template>

        <!-- 我的收藏 -->
        <template v-else-if="tab === 'favorites'">
          <h3 style="margin-top:0">我的收藏</h3>
          <div v-if="favorites.length" class="row-list">
            <router-link v-for="fp in favorites" :key="fp.id" :to="`/pets/${fp.id}`" class="item-box" style="display:flex;align-items:center;gap:12px">
              <img :src="fp.cover || '/static/pet/orange.jpg'" class="a-pic" alt="" />
              <div style="flex:1;min-width:0">
                <strong style="font-size:15px">{{ fp.name }}</strong>
                <div class="muted" style="font-size:12px">{{ fp.species }} · {{ fp.breed || '未知品种' }} · {{ fp.ageMonth ?? '-' }} 个月</div>
              </div>
              <span class="tag" :class="fp.status === 0 ? 'tag-green' : 'tag-orange'">{{ { 0: '待领养', 1: '审核中', 2: '已领养' }[fp.status] || '-' }}</span>
            </router-link>
          </div>
          <div v-else class="empty-box">还没有收藏任何毛孩子，去领养大厅逛逛吧</div>
        </template>

        <!-- 收货地址簿 -->
        <template v-else-if="tab === 'addresses'">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
            <h3 style="margin:0">收货地址簿</h3>
            <button class="btn btn-primary btn-sm" @click="openAddrModal()">+ 新增收货地址</button>
          </div>
          <div v-if="addresses.length" class="row-list">
            <div v-for="a in addresses" :key="a.id" class="item-box">
              <div class="item-top">
                <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
                  <strong style="font-size:15px">{{ a.receiver }}</strong>
                  <span class="muted num" style="font-size:13px">{{ a.receiverPhone }}</span>
                  <span v-if="a.isDefault === 1" class="tag tag-green">默认地址</span>
                  <span v-if="a.tag" class="tag tag-orange">{{ a.tag }}</span>
                </div>
                <div style="display:flex;gap:8px;align-items:center">
                  <button v-if="a.isDefault !== 1" class="btn btn-soft btn-sm" @click="onSetDefaultAddr(a)">设为默认</button>
                  <button class="btn btn-outline btn-sm" @click="openAddrModal(a)">编辑</button>
                  <button class="btn btn-outline btn-sm" style="color:var(--color-danger)" @click="onDeleteAddr(a)">删除</button>
                </div>
              </div>
              <div class="secondary" style="font-size:13px;line-height:1.6">{{ a.address }}</div>
            </div>
          </div>
          <div v-else class="empty-box">暂无保存的收货地址，抢购和购买宠物用品前可提前填写</div>
        </template>

        <!-- 资料编辑 -->
        <template v-else>
          <h3 style="margin-top:0">编辑个人资料</h3>
          <div style="max-width:460px;display:flex;flex-direction:column;gap:12px">
            <div style="display:flex;align-items:center;gap:14px">
              <div class="u-big" style="margin:0;width:56px;height:56px;font-size:22px">
                <img v-if="pForm.avatar" :src="pForm.avatar" class="u-big-img" alt="头像" @error="(e) => e.target.style.display='none'" />
                <span v-else>{{ (pForm.nickname || '爪').slice(0, 1) }}</span>
              </div>
              <label class="btn btn-outline btn-sm" style="cursor:pointer;display:inline-flex;align-items:center">
                <input type="file" accept="image/*" hidden :disabled="avatarUploading" @change="onPickAvatar" />
                {{ avatarUploading ? '上传中...' : '更换头像' }}
              </label>
            </div>
            <label>昵称<input v-model="pForm.nickname" class="input" maxlength="20" /></label>
            <label>所在城市
              <select v-model="pForm.city" class="select">
                <option value="">请选择城市</option>
                <option v-if="pForm.city && !ALL_CITIES.includes(pForm.city)" :value="pForm.city">{{ pForm.city }}</option>
                <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
                  <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
                </optgroup>
              </select>
            </label>
            <label>个人简介<textarea v-model="pForm.bio" class="textarea" rows="3" maxlength="200" placeholder="介绍一下自己"></textarea></label>
            <label>联系方式
              <span class="phone-row">
                <span class="secondary">{{ phone || '未绑定' }}</span>
                <span class="tag tag-green">已保护</span>
              </span>
            </label>
            <button class="btn btn-primary" style="align-self:flex-start" :disabled="profileSaving" @click="onSaveProfile">
              {{ profileSaving ? '保存中...' : '保存资料' }}
            </button>
          </div>

          <div class="pwd-card">
            <h4 style="margin:0 0 12px">修改登录密码</h4>
            <div style="max-width:460px;display:flex;flex-direction:column;gap:12px">
              <label>原密码<input v-model="pwdForm.oldPassword" type="password" class="input" placeholder="请输入原密码" /></label>
              <label>新密码<input v-model="pwdForm.newPassword" type="password" class="input" placeholder="6~32 位新密码" /></label>
              <label>确认新密码<input v-model="pwdForm.confirmPassword" type="password" class="input" placeholder="再次输入新密码" /></label>
              <button class="btn btn-outline" style="align-self:flex-start" :disabled="pwdSaving" @click="onChangePassword">
                {{ pwdSaving ? '提交中...' : '修改密码并重新登录' }}
              </button>
            </div>
          </div>
        </template>
      </section>
    </div>

    <div v-if="addrModalOpen" class="modal-mask" @click.self="addrModalOpen = false">
      <div class="modal-box" style="max-width:460px">
        <h3 style="margin-top:0">{{ addrForm.id ? '编辑收货地址' : '新增收货地址' }}</h3>
        <div style="display:flex;flex-direction:column;gap:12px">
          <label>收货人<input v-model="addrForm.receiver" class="input" maxlength="32" placeholder="收货人姓名" /></label>
          <label>手机号<input v-model="addrForm.receiverPhone" class="input" maxlength="11" placeholder="11 位手机号" /></label>
          <label>详细地址<textarea v-model="addrForm.address" class="textarea" rows="3" maxlength="128" placeholder="省市区、街道、小区楼栋及门牌号"></textarea></label>
          <div>
            <div class="muted" style="font-size:12px;margin-bottom:6px">标签（可选）</div>
            <div style="display:flex;gap:8px;flex-wrap:wrap">
              <button
                v-for="tg in ['家','公司','学校','救助点']"
                :key="tg"
                type="button"
                class="ord-tab"
                :class="{ active: addrForm.tag === tg }"
                @click="addrForm.tag = addrForm.tag === tg ? '' : tg"
              >{{ tg }}</button>
            </div>
          </div>
          <label style="flex-direction:row;align-items:center;gap:6px;cursor:pointer">
            <input v-model="addrForm.isDefault" type="checkbox" :true-value="1" :false-value="0" />
            <span>设为默认收货地址</span>
          </label>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:16px">
          <button class="btn btn-outline btn-sm" @click="addrModalOpen = false">取消</button>
          <button class="btn btn-primary btn-sm" :disabled="addrSaving" @click="onSaveAddr">{{ addrSaving ? '保存中...' : '保存' }}</button>
        </div>
      </div>
    </div>

    <div v-if="noticeOpen" class="modal-mask" @click.self="noticeOpen = false">
      <div class="modal-box">
        <h3 style="margin-top:0">领养须知 <span v-if="notice" class="tag tag-green" style="margin-left:6px">当前版本 v{{ notice.versionNo }}</span></h3>
        <pre class="notice-pre">{{ notice?.content || '暂无须知' }}</pre>
        <div style="text-align:right;margin-top:16px"><button class="btn btn-primary btn-sm" @click="noticeOpen = false">我已阅读并理解</button></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { ALL_CITIES, CITY_GROUPS, normalizeCity } from '@/utils/cities'
import { syncCityFromUser } from '@/utils/city'
import { useModalBehavior } from '@/utils/modal'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const tabKeys = ['adoptions', 'favorites', 'orders', 'addresses', 'messages', 'sign', 'edit']
const tab = ref(tabKeys.includes(route.query.tab) ? route.query.tab : 'adoptions')
const tabs = [
  { k: 'adoptions', l: '🐾 领养申请' },
  { k: 'favorites', l: '❤️ 我的收藏' },
  { k: 'orders', l: '📋 公益订单' },
  { k: 'addresses', l: '📍 收货地址' },
  { k: 'messages', l: '💬 消息中心' },
  { k: 'sign', l: '📅 每日签到' },
  { k: 'edit', l: '✏️ 资料编辑' },
]
const orderSt = { CREATING: '订单生成中', WAIT_PAY: '待支付', PENDING_SHIP: '待发货', SHIPPED: '已发货', DONE: '已完成', CANCELLED: '已取消', FAILED: '失败' }
const orderTabs = [
  { v: undefined, l: '全部' },
  { v: 5, l: '待支付' },
  { v: 1, l: '待发货' },
  { v: 2, l: '已发货' },
  { v: 3, l: '已完成' },
  { v: 6, l: '已取消' },
]
const orderStatus = ref(undefined)
const orderPage = ref(1)
const orderSize = 10
const orderTotal = ref(0)
const orderPages = computed(() => Math.max(1, Math.ceil(orderTotal.value / orderSize)))
const msgPage = ref(1)
const msgSize = 15
const msgTotal = ref(0)
const msgPages = computed(() => Math.max(1, Math.ceil(msgTotal.value / msgSize)))
const adoptions = ref([])
const favorites = ref([])
const addresses = ref([])
const addrModalOpen = ref(false)
const addrSaving = ref(false)
const addrForm = reactive({ id: null, receiver: '', receiverPhone: '', address: '', tag: '', isDefault: 0 })
const timelines = reactive({})
const msgType = ref('')
const orders = ref([])
const messages = ref([])
const unread = computed(() => userStore.unreadCount)
const unreadByType = computed(() => userStore.unreadByType)
const signInfo = ref(null)
const notice = ref(null)
const noticeOpen = ref(false)
const phone = ref('')
const counts = reactive({ following: 0, posts: 0, followers: 0 })
const pForm = reactive({ nickname: '', city: '', bio: '', avatar: '' })
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdSaving = ref(false)
const profileSaving = ref(false)
const avatarUploading = ref(false)
const signing = ref(false)
const actingOrderNo = ref('')
const loadedTabs = reactive({})
const uid = computed(() => userStore.user?.userId)
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '')

useModalBehavior(addrModalOpen, () => { if (!addrSaving.value) addrModalOpen.value = false })
useModalBehavior(noticeOpen, () => { noticeOpen.value = false })

// 签到日历
const now = new Date()
const year = now.getFullYear()
const month = now.getMonth() + 1
const todayDate = now.getDate()
const daysInMonth = new Date(year, month, 0).getDate()
const firstDow = new Date(year, month - 1, 1).getDay()
const leadingBlanks = (firstDow + 6) % 7
const signedSet = computed(() => new Set(signInfo.value?.monthSignedDays || []))

async function loadOrders(p = orderPage.value) {
  orderPage.value = p
  const res = await http.get('/api/orders/mine', { params: { status: orderStatus.value, page: orderPage.value, size: orderSize } })
  orders.value = res.list || []
  orderTotal.value = res.total || 0
}
async function loadMessages(p = msgPage.value) {
  msgPage.value = p
  const [ms] = await Promise.all([
    http.get('/api/messages', { params: { type: msgType.value || undefined, page: msgPage.value, size: msgSize } }),
    userStore.fetchUnread(),
  ])
  messages.value = ms.list || []
  msgTotal.value = ms.total || 0
}

function filterMessages(t) {
  msgType.value = t
  loadMessages(1)
}

async function toggleTimeline(appId) {
  if (timelines[appId]) {
    delete timelines[appId]
    return
  }
  const detail = await http.get(`/api/adoptions/${appId}`)
  timelines[appId] = detail.timeline || []
}

function switchTab(k) {
  tab.value = k
  router.replace({ query: { ...route.query, tab: k } })
  ensureTabLoaded(k)
}

async function ensureTabLoaded(k) {
  if (!userStore.isLoggedIn || loadedTabs[k]) return
  loadedTabs[k] = true
  if (k === 'adoptions') {
    adoptions.value = (await http.get('/api/adoptions/mine').catch(() => [])) || []
  } else if (k === 'favorites') {
    favorites.value = (await http.get('/api/pets/favorites').catch(() => [])) || []
  } else if (k === 'orders') {
    await loadOrders(1)
  } else if (k === 'addresses') {
    await loadAddresses()
  } else if (k === 'messages') {
    await loadMessages(1)
  } else if (k === 'sign') {
    signInfo.value = await http.get('/api/user/sign/info').catch(() => null)
  }
}

async function loadAll() {
  if (!userStore.isLoggedIn) return
  const me = await userStore.fetchMe()
  phone.value = me?.phone || ''
  Object.assign(pForm, {
    nickname: me.nickname || '',
    city: normalizeCity(me.city) || '',
    bio: me.bio || '',
    avatar: me.avatar || '',
  })
  syncCityFromUser(me)
  const [si, hm] = await Promise.all([
    http.get('/api/user/sign/info').catch(() => null),
    http.get(`/api/users/${me.id}/home`).catch(() => null),
    userStore.fetchUnread().catch(() => null),
  ])
  signInfo.value = si
  loadedTabs.sign = true
  counts.following = hm?.followingCount || 0
  counts.posts = hm?.postCount || 0
  counts.followers = hm?.followerCount || 0
  await ensureTabLoaded(tab.value)
}

async function loadAddresses() {
  try {
    addresses.value = (await http.get('/api/addresses')) || []
  } catch { /* ignore */ }
}

function openAddrModal(row = null) {
  if (row) {
    Object.assign(addrForm, {
      id: row.id,
      receiver: row.receiver || '',
      receiverPhone: row.receiverPhone || '',
      address: row.address || '',
      tag: row.tag || '',
      isDefault: row.isDefault === 1 ? 1 : 0,
    })
  } else {
    Object.assign(addrForm, {
      id: null,
      receiver: '',
      receiverPhone: '',
      address: '',
      tag: '',
      isDefault: addresses.value.length === 0 ? 1 : 0,
    })
  }
  addrModalOpen.value = true
}

async function onSaveAddr() {
  if (!addrForm.receiver.trim()) return toast('请填写收货人姓名')
  if (!/^1[3-9]\d{9}$/.test(addrForm.receiverPhone.trim())) return toast('请填写正确的 11 位手机号')
  if (!addrForm.address.trim()) return toast('请填写收货地址')
  addrSaving.value = true
  try {
    const payload = {
      receiver: addrForm.receiver.trim(),
      receiverPhone: addrForm.receiverPhone.trim(),
      address: addrForm.address.trim(),
      tag: addrForm.tag || null,
      isDefault: addrForm.isDefault,
    }
    if (addrForm.id) {
      await http.put(`/api/addresses/${addrForm.id}`, payload)
      toast('地址已更新')
    } else {
      await http.post('/api/addresses', payload)
      toast('地址已添加')
    }
    addrModalOpen.value = false
    await loadAddresses()
  } finally {
    addrSaving.value = false
  }
}

async function onSetDefaultAddr(a) {
  await http.post(`/api/addresses/${a.id}/default`)
  toast('已设为默认地址')
  await loadAddresses()
}

async function onDeleteAddr(a) {
  if (!window.confirm(`确认删除「${a.receiver}」的收货地址吗？`)) return
  await http.delete(`/api/addresses/${a.id}`)
  toast('已删除')
  await loadAddresses()
}

function switchOrderStatus(v) {
  orderStatus.value = v
  loadOrders(1)
}

async function onSign() {
  if (signing.value || signInfo.value?.signedToday) return
  signing.value = true
  try {
    signInfo.value = await http.post('/api/user/sign')
    try { await userStore.fetchMe() } catch { /* ignore */ }
    toast(`签到成功！获得 ${signInfo.value.pointsGain} 积分`)
  } finally {
    signing.value = false
  }
}

async function onCancelAdoption(id) {
  if (!window.confirm('确认撤回本次领养申请吗？')) return
  await http.post(`/api/adoptions/${id}/cancel`)
  toast('已撤回申请，宠物已恢复待领养')
  adoptions.value = await http.get('/api/adoptions/mine')
}

async function onPayOrder(orderNo) {
  if (actingOrderNo.value) return
  actingOrderNo.value = orderNo
  try {
    await http.post(`/api/orders/${orderNo}/pay`)
    toast('支付成功，等待救助站发货')
    await loadOrders()
  } finally {
    actingOrderNo.value = ''
  }
}

async function onCancelOrder(orderNo) {
  if (actingOrderNo.value) return
  if (!window.confirm('确认取消该公益订单吗？')) return
  actingOrderNo.value = orderNo
  try {
    await http.post(`/api/orders/${orderNo}/cancel`)
    toast('订单已取消，库存已退回')
    await loadOrders()
  } finally {
    actingOrderNo.value = ''
  }
}

async function onConfirm(orderNo) {
  if (actingOrderNo.value) return
  actingOrderNo.value = orderNo
  try {
    await http.post(`/api/orders/${orderNo}/confirm`)
    toast('已确认收货')
    await loadOrders()
  } finally {
    actingOrderNo.value = ''
  }
}

async function onReadOne(m) {
  if (m.isRead) return
  await http.post(`/api/messages/${m.id}/read`)
  m.isRead = 1
  await userStore.fetchUnread()
}

async function onReadAll() {
  await http.post('/api/messages/read-all')
  toast('已全部标为已读')
  loadMessages()
}

async function onPickAvatar(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  if (file.type && !file.type.startsWith('image/')) return toast('仅支持图片文件')
  if (file.size > 5 * 1024 * 1024) return toast('图片不能超过 5MB')
  avatarUploading.value = true
  try {
    const fd = new FormData()
    fd.append('file', file)
    pForm.avatar = await http.post('/api/upload', fd)
  } finally {
    avatarUploading.value = false
  }
}

async function onSaveProfile() {
  if (profileSaving.value) return
  if (!pForm.nickname || !pForm.nickname.trim()) return toast('昵称不能为空白')
  profileSaving.value = true
  try {
    await http.put('/api/user/me', {
      nickname: pForm.nickname.trim(),
      city: pForm.city,
      bio: pForm.bio,
      avatar: pForm.avatar || '',
    })
    await userStore.fetchMe()
    syncCityFromUser({ city: pForm.city })
    toast('资料已更新')
  } finally {
    profileSaving.value = false
  }
}

async function onChangePassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword || !pwdForm.confirmPassword) {
    return toast('请完整填写密码信息')
  }
  if (pwdForm.newPassword.length < 6 || pwdForm.newPassword.length > 32) {
    return toast('新密码长度需在 6~32 位之间')
  }
  if (pwdForm.newPassword !== pwdForm.confirmPassword) {
    return toast('两次输入的新密码不一致')
  }
  pwdSaving.value = true
  try {
    await http.post('/api/user/password', pwdForm)
    toast('密码修改成功，请重新登录')
    await userStore.logout()
    router.push('/login')
  } finally {
    pwdSaving.value = false
  }
}

async function openNotice() {
  if (!notice.value) {
    let shelterId = 1
    try {
      const shelters = await http.get('/api/shelters') || []
      const city = normalizeCity(userStore.user?.city || '')
      const matched = shelters.find((s) => city && (s.address || '').replace(/市/g, '').includes(city))
      shelterId = matched?.id || shelters[0]?.id || 1
    } catch { /* ignore */ }
    try { notice.value = await http.get(`/api/shelters/${shelterId}/notice`) } catch { /* ignore */ }
  }
  noticeOpen.value = true
}

async function onLogout() {
  await userStore.logout()
  router.push('/')
}

watch(() => route.query.tab, (t) => {
  if (tabKeys.includes(t) && t !== tab.value) {
    tab.value = t
    ensureTabLoaded(t)
  }
})
onMounted(loadAll)
</script>

<style scoped>
.profile-grid { display: grid; grid-template-columns: 280px 1fr; gap: 20px; align-items: start; }
.side-card { padding: 22px 18px; text-align: center; }
.u-big {
  width: 68px; height: 68px; border-radius: 50%; margin: 0 auto; background: var(--color-primary-soft);
  color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-size: 28px; font-weight: 700; overflow: hidden;
}
.u-big-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.side-stats {
  display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px; margin-top: 14px; padding: 12px 0;
  border-top: 1px solid var(--color-border-default); border-bottom: 1px solid var(--color-border-default);
}
.ss-item { display: flex; flex-direction: column; align-items: center; gap: 2px; color: var(--color-text-secondary); font-size: 11px; }
.ss-item strong { font-size: 18px; color: var(--color-primary); }
.ss-item:hover strong { color: var(--color-primary-hover); }
.sign-mini {
  display: flex; align-items: center; gap: 8px; margin-top: 12px; padding: 10px 12px;
  border-radius: var(--radius-md); background: var(--color-primary-soft);
}
.side-nav { display: flex; flex-direction: column; gap: 6px; margin-top: 16px; text-align: left; }
.side-nav button, .side-link {
  padding: 9px 12px; border-radius: var(--radius-sm); border: none; background: transparent;
  cursor: pointer; text-align: left; color: var(--color-text-secondary); font-size: 14px;
  display: flex; align-items: center; gap: 6px;
}
.side-nav button:hover, .side-link:hover { background: var(--color-bg-subtle); color: var(--color-text-primary); }
.side-nav button.active { background: var(--color-brand-green); color: #fff; font-weight: 600; }
.side-nav button.active .red-badge { background: #fff; color: var(--color-danger); }
.side-nav button.active .red-dot { box-shadow: 0 0 0 1.5px rgba(255, 255, 255, 0.85); }
.side-nav button.danger { color: var(--color-danger); margin-top: 8px; }
.red-badge {
  margin-left: auto; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 999px; background: var(--color-danger);
  color: #fff; font-size: 11px; display: inline-flex; align-items: center; justify-content: center;
}
.red-dot {
  margin-left: auto; width: 8px; height: 8px; border-radius: 50%; background: var(--color-danger); flex-shrink: 0;
}
.main-panel { padding: 24px; min-height: 420px; }
.main-panel h3 { margin-top: 0; }
.main-panel label { font-size: 13px; color: var(--color-text-secondary); display: flex; flex-direction: column; gap: 5px; }
.row-list { display: flex; flex-direction: column; gap: 12px; }
.item-box { padding: 14px 16px; border-radius: var(--radius-md); background: var(--color-bg-subtle); border: 1px solid var(--color-border-default); }
.item-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px; gap: 10px; }

/* 领养进度 */
.banner { padding: 9px 12px; border-radius: 10px; font-size: 13px; font-weight: 600; }
.banner.orange { background: #FCE9D7; color: #C97024; }
.banner.green { background: #EAF2EC; color: #4E7D5B; }
.banner.red { background: #FDECEC; color: #DF534B; }
.banner.gray { background: #EEECE8; color: #6E726D; }
.order-top { display: flex; justify-content: space-between; align-items: center; gap: 10px; }
.a-pic { width: 58px; height: 58px; border-radius: 12px; object-fit: cover; object-position: center 22%; }
.timeline { margin-top: 12px; padding-top: 12px; border-top: 1px dashed var(--color-border-default); display: flex; flex-direction: column; gap: 10px; }
.tl-step { display: flex; align-items: flex-start; gap: 10px; font-size: 12px; color: var(--color-text-muted); }
.tl-step > span { width: 20px; height: 20px; border-radius: 50%; background: #EFECE7; display: flex; align-items: center; justify-content: center; font-size: 11px; flex-shrink: 0; }
.tl-step.done > span { background: var(--color-brand-green); color: #fff; }
.tl-step.curr > span { background: var(--color-primary); color: #fff; }
.tl-step strong { display: block; color: var(--color-text-primary); font-size: 13px; }
.tl-step small { display: block; font-size: 11px; color: var(--color-text-muted); }

/* 订单 */
.ord-tabs { display: flex; gap: 6px; }
.ord-tab {
  border: 1px solid var(--color-border-default); background: #fff; border-radius: var(--radius-pill);
  padding: 4px 12px; font-size: 12px; color: var(--color-text-secondary); cursor: pointer;
}
.ord-tab.active { background: var(--color-primary); border-color: var(--color-primary); color: #fff; font-weight: 600; }
.order-body { display: flex; align-items: center; gap: 12px; margin-top: 6px; }
.o-pic { width: 64px; height: 64px; border-radius: 10px; object-fit: cover; flex-shrink: 0; }
.log-strip { margin-top: 8px; padding: 6px 10px; border-radius: 8px; background: var(--color-brand-green-soft); color: var(--color-brand-green); font-size: 12px; }

/* 消息 */
.msg-cats { display: grid; grid-template-columns: repeat(5, 1fr); text-align: center; padding: 14px 4px; margin-bottom: 12px; gap: 4px; }
.mc-item {
  display: flex; flex-direction: column; align-items: center; gap: 6px; font-size: 12px; color: var(--color-text-secondary);
  border: none; background: transparent; cursor: pointer; padding: 8px 4px; border-radius: var(--radius-md);
  transition: background var(--transition-fast), color var(--transition-fast);
}
.mc-item:hover { background: var(--color-bg-subtle); }
.mc-item.active { background: var(--color-primary-soft); color: var(--color-primary); font-weight: 600; }
.mc-ic, .m-ic { width: 42px; height: 42px; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; font-size: 19px; flex-shrink: 0; }
.mc-ic { position: relative; }
.mc-badge {
  position: absolute; top: -4px; right: -6px; min-width: 17px; height: 17px; padding: 0 4px;
  border-radius: 999px; background: var(--color-danger); color: #fff; font-size: 10px;
  line-height: 15px; font-weight: 700; text-align: center; border: 1.5px solid #fff;
}
.m-ic { width: 38px; height: 38px; font-size: 18px; }
.mc-ic.orange, .m-ic.orange { background: #FCE9D7; }
.mc-ic.green, .m-ic.green { background: #EAF2EC; }
.msg-row { display: flex; gap: 12px; align-items: flex-start; cursor: pointer; transition: border-color var(--transition-fast); }
.msg-row.unread { border-color: #f4cfa9; background: #FFF9F2; }
.msg-row:hover { border-color: var(--color-primary); }
.unread-dot { display: inline-block; width: 7px; height: 7px; border-radius: 50%; background: var(--color-primary); margin-left: 4px; vertical-align: middle; }

/* 签到 */
.sign-hero { text-align: center; padding: 10px 0 18px; border-bottom: 1px dashed var(--color-border-default); }
.big-days { font-size: 20px; font-weight: 800; margin-bottom: 4px; }
.big-days span { font-size: 34px; color: var(--color-primary); margin: 0 3px; }
.milestones { display: grid; grid-template-columns: repeat(4, 1fr); margin-top: 16px; font-size: 12px; color: var(--color-text-muted); }
.ms-item { display: flex; flex-direction: column; align-items: center; gap: 4px; }
.ms-item span { width: 24px; height: 24px; border-radius: 50%; background: #EFECE7; display: flex; align-items: center; justify-content: center; font-weight: 700; }
.ms-item.done { color: var(--color-brand-green); }
.ms-item.done span { background: var(--color-brand-green); color: #fff; }
.calendar { padding-top: 16px; }
.cal-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.cal-head, .cal-grid { display: grid; grid-template-columns: repeat(7, 1fr); text-align: center; gap: 6px; }
.cal-head { font-size: 12px; color: var(--color-text-muted); margin-bottom: 8px; }
.cal-day { height: 36px; display: flex; align-items: center; justify-content: center; border-radius: 50%; font-size: 13px; }
.cal-day.signed { background: var(--color-brand-green); color: #fff; font-weight: 600; }
.cal-day.today:not(.signed) { border: 2px solid var(--color-primary); color: var(--color-primary); font-weight: 700; }

.phone-row { display: inline-flex; align-items: center; gap: 8px; padding: 9px 0; }
.notice-pre { margin: 0; white-space: pre-wrap; font-family: inherit; line-height: 1.8; font-size: 13px; color: var(--color-text-secondary); }
.pwd-card { margin-top: 24px; padding-top: 20px; border-top: 1px dashed var(--color-border-default); }
.pager-bar { display: flex; align-items: center; justify-content: center; gap: 12px; margin-top: 16px; }

@media (max-width: 860px) { .profile-grid { grid-template-columns: 1fr; } }
</style>
