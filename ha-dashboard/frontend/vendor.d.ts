// 各パッケージで使用する API のみを宣言する。
declare module '@alpinejs/csp' {
  const Alpine: {
    data<T extends object>(name: string, factory: () => T): void
    start(): void
  }
  export default Alpine
}

declare module 'mailcheck' {
  const Mailcheck: {
    run(options: {
      email: string
      domains: string[]
      suggested: (result: { full: string }) => void
    }): void
  }
  export default Mailcheck
}
