# Fast Trading 的 26.4.1 Fabric 开发备注

这些是实现本模组时在 Minecraft 26.4.1 / Fabric Loader 0.20.1 / Fabric API 0.170.1 上实际验证过的要点，供后续维护参考。

## 映射与 Mixin

- 该环境官方名称已可直接编译，无需 Yarn；Loom 构建配置里没有 `mappings` 也能工作。
- 没有 refMap 时，不要在 Mixin 里 `@Shadow` 父类成员。只要访问父类字段，就给**声明该字段的类**建 `@Accessor` 接口，再强制转换调用。例如 `leftPos`/`topPos` 的访问器挂在 `AbstractContainerScreen`，`tradeArea` 的访问器挂在 `MerchantScreen`。
- 本模组使用的访问器/调用器都针对目标类自身声明的私有成员：
  - `MerchantMenu#trader`
  - `MerchantScreen#tradeArea`、`#tradesChanged`
  - `AbstractVillager#addOffersFromTradeSet`
  - `Villager#updateSpecialPrices`
  - `ScrollableLayout#content`

## 26.4.1 API 差异

- `Commands.literal(...).requires(...)` 不能传普通 lambda（会在加载数据包阶段抛 `Unsupported predicate`）。必须使用 `Commands.hasPermission(new PermissionCheck.Require(...))` 或 Fabric 的权限谓词。
- `EditBox#setFilter` 已不存在；本模组通过继承 `EditBox` 重写 `insertText` 实现数字过滤。
- `Mth` 已没有整数 `clamp`，使用 `Math.clamp`。
- `MerchantScreen` 的交易数据来自 `TradeSet` 资源，交易行是私有内部类 `TradeOfferButton`；生成新交易时复用 `AbstractVillager#addOffersFromTradeSet`，这样战利品上下文、随机序列和数据包交易表的行为与原版一致。

## 交易列表与预览

- `MerchantScreen#createScrollableLayout` 会把一个 `ScrollableLayout` 容器加入 Screen；当前交易行是 `LinearLayout` 的内容，由该容器负责裁剪、绘制和滚动。
- 通过 `ScrollableLayout#content` 访问器往 `LinearLayout` 追加自定义 Widget 后，必须重新调用 `ScrollableLayout#arrangeElements()`；它会刷新容器子控件、内容高度和滚动条。
- 预览行是禁用的普通 `AbstractWidget`（`active = false`），不会接收点击或选择交易；绘制仍走原版交易行的 88×20 位置、图标/箭头/数量布局，再覆盖一层灰色让它们呈现“未解锁”外观。
- 客户端在刷新期间每 tick 会收到新的交易列表数据包并重建列表；服务端先发送新预览、再发送当前交易，客户端就能在同一个重建周期里同时拿到当前交易和最新灰色预览。

## 顶部控制栏

- 控制栏是附加在原版 MerchantScreen 上方的独立 `Screen` 可渲染控件：276×36 的原版灰色面板，使用原版 `Button` 和 `EditBox`。不修改 `imageWidth`/`imageHeight`，也不调整交易列表的尺寸或位置。
- 交易界面会先绘制普通 renderables，再绘制标签和物品槽。因此自定义目标选择器必须最后绘制：本模组在 `AbstractContainerScreen#extractRenderState` 的 TAIL 里调用 `renderTopLayer`。
- 打开目标选择器时同时隐藏底层控制栏控件，避免底层按钮的悬停提示盖在选择器上。
- 收起控制栏时把按钮栏缩成一个 `Fast Trading` 标签；收起操作会停止隐藏中的刷新并收起预览。

## 固定（pinning）机制

- 每个图书管理员对应一份“未来等级 → 交易列表”的内存映射。
- 打开预览时生成并固定尚未固定等级的交易；刷新时把未来等级整体重新生成并固定，与当前交易同步。
- 在实际升级注入 `Villager#increaseMerchantCareer` 的 HEAD：如果下一等级有固定交易，就取消原方法，按原版方式设置等级、把固定交易**追加**到现有交易列表，并调用 `updateSpecialPrices`。这保证已使用过的低等级交易仍保留，新等级交易与预览一致。
