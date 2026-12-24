// 核心修改：只导入包名，不再指定内部路径
import JSEncrypt from 'jsencrypt'

// 密钥对生成 http://web.chacuo.net/netrsakeypair
const publicKey = 'MFwwDQYJKoZIhvcNAQEBBQADSwAwSAJBANL378k3RiZHWx5AfJqdH9xRNBmD9wGD\n' +
	'2iRe41HdTNF8RUhNnHit5NpMNtGL0NPTSSpPjjI1kJfVorRvaQerUgkCAwEAAQ==' // 替换成你实际的公钥

// 加密方法（逻辑完全保留，仅修改导入方式）
export function encrypt(txt) {
  // 增加空值校验，避免报错
  if (!txt) {
    console.error('加密失败：待加密文本不能为空')
    return ''
  }
  const encryptor = new JSEncrypt()
  encryptor.setPublicKey(publicKey) // 设置公钥
  const encrypted = encryptor.encrypt(txt) // 对需要加密的数据进行加密
  return encrypted || '' // 防止加密结果为 null
}