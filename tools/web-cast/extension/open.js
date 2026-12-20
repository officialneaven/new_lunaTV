chrome.action.onClicked.addListener(tab => {
  chrome.tabs.create({url: chrome.runtime.getURL("index.html"), windowId: tab.windowId})
})
