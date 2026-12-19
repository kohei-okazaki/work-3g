// CSP 版と既存の入力補助ライブラリで使用する API のみを宣言する。
declare module '@alpinejs/csp' {
  const Alpine: {
    data<T extends object>(name: string, factory: () => T): void
    start(): void
  }
  export default Alpine
}

declare const Mailcheck: {
  run(options: {
    email: string
    domains: string[]
    suggested: (result: { full: string }) => void
  }): void
}

declare class Mprogress {
  set(fraction: number): void
}

declare function jQuery(form: HTMLFormElement): {
  validationEngine(options: { promptPosition: string }): void
}
