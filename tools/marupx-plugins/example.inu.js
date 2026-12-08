// ==InuPlugin==
// @id marupx.demo
// @name MarupX INU demo
// @version 1.0.0
// @platform android
// @plugin-api 1
// ==/InuPlugin==
const page = inu.ui.settingsPage({title:'Example',items:()=>[
  inu.ui.header('MarupX compatibility demo'),
  inu.ui.check({id:'demo',text:'Enabled',checked:localStorage.getItem('enabled')==='1',onChange:v=>localStorage.setItem('enabled',v?'1':'0')})
]});
inu.registerSettings(page);
