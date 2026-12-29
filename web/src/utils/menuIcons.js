import { Box, Document, Folder, Goods, House, Key, List, Message, Operation, Setting, Shop, Tickets, User, Wallet } from '@element-plus/icons-vue'

export const menuIcons = { Folder, House, Goods, Shop, Box, Tickets, Wallet, Message, User, Setting, Key, List, Document, Operation }
export const iconNames = {
  Folder: '文件夹', House: '首页', Goods: '商品', Shop: '店铺', Box: '仓库', Tickets: '订单', Wallet: '钱包',
  Message: '消息', User: '用户', Setting: '设置', Key: '权限', List: '列表', Document: '文档', Operation: '操作'
}
export function chosenIcon(name) {
  return Object.hasOwn(menuIcons, name) ? menuIcons[name] : null
}
