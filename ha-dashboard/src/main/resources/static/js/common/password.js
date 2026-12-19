document.querySelectorAll("#password-check, #confirmPassword-check").forEach(function (checkbox) {
  const input = document.getElementById(checkbox.id.replace("-check", ""));
  checkbox.addEventListener("change", function () {
    input.type = checkbox.checked ? "text" : "password";
  });
});
