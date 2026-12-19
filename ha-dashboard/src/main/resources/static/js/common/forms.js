document.querySelectorAll("form[data-validation-position]").forEach(function (form) {
  $(form).validationEngine({ promptPosition: form.dataset.validationPosition });
});

document.querySelectorAll("form[data-progress-fields]").forEach(function (form) {
  const names = form.dataset.progressFields.split(" ");
  const progress = new Mprogress();
  form.addEventListener("change", function (event) {
    if (names.includes(event.target.name)) {
      const filled = names.filter(name => form.elements.namedItem(name)?.value);
      progress.set(filled.length / names.length);
    }
  });
});

const suggestion = document.getElementById("suggest");
if (suggestion) {
  const address = document.getElementById("mailAddress");
  $(address).on("blur", function () {
    suggestion.textContent = "";
    $(address).mailcheck({
      domains: ["gmail.com", "yahoo.co.jp", "ezweb.ne.jp", "au.com", "docomo.ne.jp",
        "i.softbank.jp", "softbank.ne.jp", "outlook.com", "outlook.jp"],
      suggested: function (_, result) {
        suggestion.textContent = result.full;
        suggestion.hidden = false;
      }
    });
  });
  suggestion.addEventListener("click", function () {
    address.value = suggestion.textContent;
    suggestion.hidden = true;
  });
}

document.querySelectorAll("[data-history-back]").forEach(button =>
  button.addEventListener("click", () => history.back()));
